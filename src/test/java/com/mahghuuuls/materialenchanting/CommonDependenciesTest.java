package com.mahghuuuls.materialenchanting;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommonDependenciesTest {
    @Test void commonSourcesAvoidClientAndOptionalGameplayImports() throws Exception {
        Path root = Paths.get(System.getProperty("materialenchanting.sources"));
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>)files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                String relative = root.relativize(file).toString().replace('\\', '/');
                if (relative.contains("/client/")) continue;
                String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                for (String line : source.split("\n")) {
                    if (!line.startsWith("import ")) continue;
                    assertFalse(line.contains(".client.") || line.contains(".onlysomanyenchants.")
                            || line.contains(".enchdesc.") || line.contains(".enchcontrol.")
                            || line.contains(".novanillaxp.") || line.contains(".inspirations."), relative + ": " + line);
                }
            }
        }
    }
}
