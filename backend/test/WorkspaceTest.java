import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import io.javalin.http.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.sql.DriverManager;

class WorkspaceTest {
    @TempDir Path folder;
    CoachStore store;
    String owner="coach",other="visitor";
    String path;

    @BeforeEach void init() throws Exception {
        path=folder.resolve("data.sqlite").toString();
        try(var db=DriverManager.getConnection("jdbc:sqlite:"+path);var statement=db.createStatement()){
            statement.execute("CREATE TABLE plans(id TEXT PRIMARY KEY, owner TEXT, published INTEGER DEFAULT 0, revision INTEGER, updated INTEGER, document TEXT)");
        }
        store=new CoachStore(path);
        for(String name:List.of(owner,other))store.authenticate(new CoachStore.Credentials(name,"only-local-testing"),true);
    }

    @AfterEach void close() throws Exception {store.close();}

    private CoachStore.Save plan(String title,int revision){
        var elements=List.of(
            new DiagramElementData(UUID.randomUUID(),"player",10,12,"blue",null,null,null,10),
            new DiagramElementData(UUID.randomUUID(),"text",20,30,"white",null,null,"Press",null),
            new DiagramElementData(UUID.randomUUID(),"zone",15,15,"yellow",20.,10.),
            new DiagramElementData(UUID.randomUUID(),"goal",95,30,"white",null,null),
            new DiagramElementData(UUID.randomUUID(),"mini-goal",55,30,"white",null,null));
        var drill=new DrillData(UUID.randomUUID(),null,"Game","",null,null,0,0,0,0,0,null,false,new DiagramData("full",elements));
        return new CoachStore.Save(new TrainingPlanData(new SessionRequirementsData(8,0,0),
            List.of(new PlannedDrillData("Game",drill,10)),title,""),revision,Map.of());
    }

    @Test void historyBinAndTactics() throws Exception {
        String id=store.save(null,owner,plan("Original",0)).id();
        store.save(id,owner,plan("Latest",1));
        store.publish(id,owner,2,true);
        assertTrue(store.history(id,other).isEmpty());
        assertThrows(ForbiddenResponse.class,()->store.restoreVersion(id,other,1,3));
        assertThrows(ConflictResponse.class,()->store.restoreVersion(id,owner,1,2));
        var restored=store.restoreVersion(id,owner,1,3);
        assertFalse(restored.published());
        assertEquals("Original",restored.document().plan().title());
        assertEquals("Latest",store.history(id,owner).getFirst().title());
        var elements=restored.document().plan().drills().getFirst().drill().diagram().elements();
        assertEquals(10,elements.getFirst().number());
        assertEquals("Press",elements.get(1).label());
        store.publish(id,owner,4,true);
        store.delete(id,owner);
        assertTrue(store.list(owner,false).isEmpty());
        assertTrue(store.list(null,true).isEmpty());
        assertThrows(NotFoundResponse.class,()->store.get(id,owner));
        assertThrows(NotFoundResponse.class,()->store.recover(id,other));
        store.close();
        store=new CoachStore(path);
        assertEquals(id,store.bin(owner).getFirst().id());
        assertFalse(store.recover(id,owner).published());
        assertThrows(NotFoundResponse.class,()->store.purge(id,owner));
        store.delete(id,owner);
        store.purge(id,owner);
        assertTrue(store.bin(owner).isEmpty());
    }

    @Test void cloudDraftConflictAndIsolation() throws Exception {
        String id=UUID.randomUUID().toString(),v=UUID.randomUUID().toString();
        var first=new CoachStore.WriteDraft(null,v,"opaque-record");
        store.writeDraft(owner,id,first);
        assertThrows(ConflictResponse.class,()->store.writeDraft(owner,id,first));
        assertTrue(store.drafts(other).isEmpty());
        store.discard(other,id,v);
        String next=UUID.randomUUID().toString();
        store.writeDraft(owner,id,new CoachStore.WriteDraft(v,next,"newer"));
        store.discard(owner,id,v);
        assertEquals("newer",store.drafts(owner).getFirst().payload());
        store.discard(owner,id,next);
        assertTrue(store.drafts(owner).isEmpty());
    }

    @Test void rosterAndAttendanceNeverEnterPublishedPlan() throws Exception {
        String id=store.save(null,owner,plan("Training",0)).id();
        var player=new TeamData.Player(UUID.randomUUID(),"Private player","Forward",9,false);
        var sheet=new TeamData.Practice(UUID.randomUUID(),id,"2026-12-15",Map.of(player.id(),"Present"));
        var request=new CoachStore.Team(null,0,new TeamData("Squad",List.of(player),List.of(sheet)));
        var team=store.saveTeam(owner,request);
        assertEquals(team,store.teams(owner).getFirst());
        assertTrue(store.teams(other).isEmpty());
        assertThrows(NotFoundResponse.class,()->store.deleteTeam(other,team.id()));
        assertThrows(NotFoundResponse.class,()->store.saveTeam(other,team));
        store.saveTeam(owner,team);
        assertThrows(ConflictResponse.class,()->store.saveTeam(owner,team));
        store.publish(id,owner,1,true);
        assertFalse(store.get(id,null).toString().contains(player.name()));
        assertThrows(BadRequestResponse.class,()->store.saveTeam(other,request));
    }
}
