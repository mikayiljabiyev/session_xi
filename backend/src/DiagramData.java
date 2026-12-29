import java.util.List;

// The first frame retains the original layout and elements for existing files.
public record DiagramData(String layout, List<DiagramElementData> elements, String caption, List<Step> steps) {
    public record Step(String layout,List<DiagramElementData> elements,String caption) {}

    public DiagramData(String layout,List<DiagramElementData> elements) {
        this(layout,elements,"",List.of());
    }

    public DiagramData {
        if (elements != null) elements = java.util.Collections.unmodifiableList(new java.util.ArrayList<>(elements));
        steps = steps == null ? List.of() : java.util.Collections.unmodifiableList(new java.util.ArrayList<>(steps));
    }
}
