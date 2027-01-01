package game;

/**
 * Supported match rulesets for Secret Hitler / El Dictador Secreto.
 */
public enum GameMode {
    CLASSIC,
    EPIC;

    /**
     * Parses a mode string, defaulting to {@link #CLASSIC} if null or blank.
     *
     * @throws IllegalArgumentException if a non-blank unrecognized value is provided.
     */
    public static GameMode parseStrict(String value) {
        if (value == null || value.isBlank()) {
            return CLASSIC;
        }
        String normalized = value.trim().toUpperCase();
        if ("EPIC".equals(normalized)) {
            return EPIC;
        }
        if ("CLASSIC".equals(normalized)) {
            return CLASSIC;
        }
        throw new IllegalArgumentException("Modo de juego inválido: '" + value + "'. Usa CLASSIC o EPIC.");
    }

    /**
     * Parses a mode string leniently, falling back to {@link #CLASSIC}.
     */
    public static GameMode fromStringOrDefault(String value) {
        if (value != null && "EPIC".equalsIgnoreCase(value.trim())) {
            return EPIC;
        }
        return CLASSIC;
    }
}
