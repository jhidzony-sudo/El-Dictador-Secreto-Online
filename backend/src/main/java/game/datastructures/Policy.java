package game.datastructures;

import java.io.Serializable;

/**
 * An immutable object that represents either a Fascist or Liberal Policy,
 * carrying a concrete Spanish law identifier, title, and editorial description.
 */
public class Policy implements Serializable {
    private static final long serialVersionUID = 2L;

    public enum Type {
        FASCIST,
        LIBERAL
    }

    private final Type type;
    private final String id;
    private final String title;
    private final String description;

    public Policy(Type type) {
        this(
                type,
                type == Type.LIBERAL ? "L00" : "F00",
                type == Type.LIBERAL ? "Ley Democrática" : "Decreto Autoritario",
                type == Type.LIBERAL
                        ? "Medida institucional orientada a proteger derechos civiles y bienestar público."
                        : "Disposición de emergencia que concentra el poder estatal y restringe libertades."
        );
    }

    public Policy(Type type, String id, String title, String description) {
        if (type == null) {
            throw new IllegalArgumentException("Policy type cannot be null.");
        }
        this.type = type;
        this.id = (id != null && !id.isBlank()) ? id : (type == Type.LIBERAL ? "L00" : "F00");
        this.title = (title != null && !title.isBlank())
                ? title
                : (type == Type.LIBERAL ? "Ley Democrática" : "Decreto Autoritario");
        this.description = description != null ? description : "";
    }

    public Type getType() {
        return this.type;
    }

    public String getId() {
        return this.id;
    }

    public String getTitle() {
        return this.title;
    }

    public String getDescription() {
        return this.description;
    }
}
