import io.javalin.http.BadRequestResponse;
import java.time.LocalDate;
import java.util.*;

record TeamData(String name, List<Player> players, List<Practice> practices) {
    record Player(UUID id, String name, String position, Integer number, boolean archived) {}
    record Practice(UUID id, String session, String date, Map<UUID,String> attendance) {}

    private static void require(boolean valid, String message) {
        if (!valid) throw new BadRequestResponse(message);
    }

    void validate() {
        require(name != null && !name.isBlank() && name.length() <= 100, "Give your team a name.");
        require(players != null && players.size() <= 150 && practices != null && practices.size() <= 500,
                "Each team supports 150 players and 500 practices.");
        Set<UUID> ids = new HashSet<>(), events = new HashSet<>();
        for (var p : players) {
            require(p != null && p.id != null && ids.add(p.id) && p.name != null && !p.name.isBlank()
                    && p.name.length() <= 100 && p.position != null && p.position.length() <= 40
                    && (p.number == null || p.number >= 0 && p.number <= 99), "Check player details.");
        }
        for (var event : practices) {
            require(event != null && event.id != null && events.add(event.id) && event.session != null
                    && event.date != null && event.attendance != null, "Incomplete attendance sheet.");
            try { LocalDate.parse(event.date); }
            catch (java.time.DateTimeException e) { throw new BadRequestResponse("Invalid training date."); }
            for (var entry : event.attendance.entrySet())
                require(ids.contains(entry.getKey()) && Arrays.asList("Present","Absent","Late","Excused").contains(entry.getValue()),
                        "Invalid attendance or player.");
        }
    }
}
