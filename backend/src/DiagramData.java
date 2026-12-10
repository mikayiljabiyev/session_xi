import java.util.List;

public record DiagramData(
    String layout,
    List<DiagramElementData> elements
) {
    public DiagramData {
        elements = List.copyOf(elements);
    }
}
