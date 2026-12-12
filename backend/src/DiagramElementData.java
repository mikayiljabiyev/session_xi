import java.util.UUID;

public record DiagramElementData(
    UUID id,
    String type,
    double x,
    double y,
    String color,
    Double dx,
    Double dy
) {}
