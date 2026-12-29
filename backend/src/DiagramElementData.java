import java.util.UUID;

public record DiagramElementData(UUID id, String type, double x, double y, String color,
                                 Double dx, Double dy, String label, Integer number) {
    public DiagramElementData(UUID id, String type, double x, double y, String color, Double dx, Double dy) {
        this(id, type, x, y, color, dx, dy, null, null);
    }
}
