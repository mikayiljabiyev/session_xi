import static org.junit.jupiter.api.Assertions.*;
import io.javalin.http.*;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CoachStoreTest {
    @TempDir Path tmp;

    private CoachStore.Save session(UUID id, UUID source, String sourcePlan, String name, int revision) {
        var diagram = new DiagramData("half", List.of(
            new DiagramElementData(UUID.randomUUID(),"player",20,30,"blue",null,null)),"Set up",List.of(new DiagramData.Step("full",List.of(),"Receive")));
        var drill = new DrillData(id,source,name,"Press",null,null,6,10,0,2,15,null,true,diagram);
        var plan = new TrainingPlanData(new SessionRequirementsData(8,0,1,10),
            List.of(new PlannedDrillData("Main part", drill, 15)), "Tuesday", "Passing");
        return new CoachStore.Save(plan, revision, sourcePlan == null ? Map.of() : Map.of(id,sourcePlan));
    }

    @Test void privateLibraryAndAttributionSurviveRestart() throws Exception {
        String path = tmp.resolve("coaches.sqlite").toString();
        var a = new CoachStore.Credentials("anna","test-password-A");
        var b = new CoachStore.Credentials("ben","test-password-B");
        UUID original = UUID.randomUUID(), copy = UUID.randomUUID();
        String copiedId;
        try (var db = new CoachStore(path)) {
            String token = db.authenticate(a,true);
            assertEquals("anna",db.coach(token));
            db.logout(token);
            assertNull(db.coach(token));
            assertThrows(UnauthorizedResponse.class,()->db.authenticate(new CoachStore.Credentials("anna",b.password()),false));
            db.authenticate(b,true);
            var one = db.save(null,"anna",session(original,null,null,"Rondo",0));
            var two = db.save(null,"anna",session(UUID.randomUUID(),null,null,"Passing",0));
            assertEquals(2,db.list("anna",false).size());
            assertTrue(db.list("ben",false).isEmpty());
            assertThrows(NotFoundResponse.class,()->db.get(one.id(),"ben"));
            assertThrows(NotFoundResponse.class,()->db.get(one.id(),null));
            assertThrows(NotFoundResponse.class,()->db.delete(one.id(),"ben"));
            assertThrows(NotFoundResponse.class,()->db.save(null,"ben",session(copy,original,one.id(),"Copy",0)));
            db.publish(one.id(),"anna",1,true);
            assertEquals(1,db.list(null,true).size());
            assertTrue(db.get(one.id(),null).published());
            assertThrows(ForbiddenResponse.class,()->db.publish(one.id(),"ben",2,false));
            assertThrows(ForbiddenResponse.class,()->db.save(one.id(),"ben",session(copy,null,null,"Other",2)));
            assertThrows(ConflictResponse.class,()->db.save(one.id(),"anna",session(original,null,null,"Old",1)));
            var adapted = db.save(null,"ben",session(copy,original,one.id(),"4v2",0));
            copiedId = adapted.id();
            assertFalse(adapted.published());
            assertEquals("Rondo",db.get(one.id(),"anna").document().plan().drills().getFirst().drill().name());
            db.publish(one.id(),"anna",2,false);
            assertThrows(NotFoundResponse.class,()->db.get(one.id(),"ben"));
            db.delete(one.id(),"anna");
            assertEquals(two.id(),db.list("anna",false).getFirst().id());
        }
        try (var db = new CoachStore(path)) {
            assertEquals("ben",db.coach(db.authenticate(b,false)));
            var kept = db.get(copiedId,"ben").document();
            assertEquals(10,kept.plan().requirements().availableMinutes());
            assertEquals("blue",kept.plan().drills().getFirst().drill().diagram().elements().getFirst().color());
            var edited = db.save(copiedId,"ben",session(copy,null,null,"5v2",1));
            assertEquals(new CoachStore.Credit("anna",original),edited.document().credits().get(copy));
            UUID next = UUID.randomUUID();
            var again = db.save(null,"ben",session(next,copy,copiedId,"5v3",0));
            assertEquals(new CoachStore.Credit("anna",original),again.document().credits().get(next));
        }
    }

    @Test void invalidPlansAreRejected() {
        assertThrows(BadRequestResponse.class,()->PlanValidation.check(null));
        assertThrows(BadRequestResponse.class,()->PlanValidation.check(session(UUID.randomUUID(),null,null,"  ",0).plan()));
        var data = session(UUID.randomUUID(),null,null,"Drill",0).plan();
        var drill = data.drills().getFirst();
        assertThrows(BadRequestResponse.class,()->PlanValidation.check(
            new TrainingPlanData(data.requirements(),List.of(drill,drill),"Duplicate","")));
    }

    @Test void recoveryRotatesPasswordAndSessions() throws Exception {
        try (var db=new CoachStore(":memory:")) {
            var jane=new CoachStore.Credentials("jane","password-example");
            String first=db.authenticate(jane,true);
            String second=db.authenticate(jane,false);
            String vault=db.vault("jane");
            assertEquals(1,db.revokeOthers("jane",first));
            assertNull(db.coach(second));
            assertEquals("jane",db.coach(first));
            assertNull(db.coach(AccountSecurity.digest(first)));
            String old=db.recoveryCode("jane",jane.password());
            String code=db.recoveryCode("jane",jane.password());
            assertThrows(UnauthorizedResponse.class,()->db.reset(new CoachStore.Reset("jane",old,"replaced-password")));
            var reset=new CoachStore.Reset("jane",code,"replaced-password");
            db.reset(reset);
            assertThrows(UnauthorizedResponse.class,()->db.reset(reset));
            assertNull(db.coach(first));
            assertThrows(UnauthorizedResponse.class,()->db.authenticate(jane,false));
            assertEquals("jane",db.coach(db.authenticate(new CoachStore.Credentials("jane",reset.password()),false)));
            assertEquals(vault,db.vault("jane"));
        }
    }

    @Test void libraryRetainsStepsAndCreditAfterSourceRemoval() throws Exception {
        try (var db=new CoachStore(":memory:")) {
            db.authenticate(new CoachStore.Credentials("anna","password-anna"),true);
            db.authenticate(new CoachStore.Credentials("pete","password-pete"),true);
            var source=UUID.randomUUID();
            var item=db.save(null,"anna",session(source,null,null,"Passing",0));
            assertThrows(NotFoundResponse.class,()->db.bookmark("pete",item.id(),source.toString()));
            db.publish(item.id(),"anna",1,true);
            var b=db.bookmark("pete",item.id(),source.toString());
            db.delete(item.id(),"anna");
            assertEquals(b,db.library("pete").getFirst());
            assertEquals("Receive",b.entry().drill().diagram().steps().getFirst().caption());
            assertTrue(db.library("anna").isEmpty());
            String ref="library:"+b.id();
            UUID copy=UUID.randomUUID();
            assertThrows(NotFoundResponse.class,()->db.save(null,"anna",session(copy,source,ref,"Copy",0)));
            var saved=db.save(null,"pete",session(copy,source,ref,"Adapted",0));
            db.forget("pete",b.id());
            assertTrue(db.library("pete").isEmpty());
            assertEquals(new CoachStore.Credit("anna",source),saved.document().credits().get(copy));
        }
    }

    @Test void accountThrottleAndLimits() {
        var limiter=new AccountSecurity();
        for(int i=0;i<8;i++)limiter.failed("test");
        assertThrows(TooManyRequestsResponse.class,()->limiter.check("test"));
        assertDoesNotThrow(()->limiter.check("other"));
        var p=session(UUID.randomUUID(),null,null,"x".repeat(161),1).plan();
        assertThrows(BadRequestResponse.class,()->PlanValidation.check(p));
    }
}
