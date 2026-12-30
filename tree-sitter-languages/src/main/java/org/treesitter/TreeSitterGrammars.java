package org.treesitter;

import org.treesitter.utils.NativeUtils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The languages that <code>grammars.tsv</code> lists. Each has a library of its own, which is loaded
 * when something needs it.
 */
public final class TreeSitterGrammars {

    private static final Map<String, String> SYMBOLS = readSymbols();

    private TreeSitterGrammars() {
    }

    /**
     * @return The ids that {@link #load(String)} takes.
     */
    public static Set<String> ids() {
        return SYMBOLS.keySet();
    }

    /**
     * Load a language.
     *
     * @param id Id of the language, e.g. yaml.
     * @return The language.
     */
    public static TSLanguage load(String id) {
        String symbol = SYMBOLS.get(id);
        if (symbol == null) {
            throw new IllegalArgumentException("Unknown language: " + id);
        }
        return TSLanguage.load(NativeUtils.loadedLibPath("lib/tree-sitter-" + id), symbol);
    }

    private static Map<String, String> readSymbols() {
        Map<String, String> symbols = new LinkedHashMap<>();
        try (InputStream stream = TreeSitterGrammars.class.getResourceAsStream("grammars.tsv");
             BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] columns = line.split("\t");
                symbols.put(columns[0], columns[1]);
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to read the list of grammars", e);
        }
        return Collections.unmodifiableMap(symbols);
    }
}
