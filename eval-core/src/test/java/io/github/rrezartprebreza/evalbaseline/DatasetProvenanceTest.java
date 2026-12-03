package io.github.rrezartprebreza.evalbaseline;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatasetProvenanceTest {
    @TempDir Path dir;

    @Test void hashesExactBytesAndPreservesParsedRows() throws Exception {
        Path file = dir.resolve("cases.csv");
        Files.writeString(file, "id\none\n");
        var snapshot = Datasets.readSnapshot(file);
        assertEquals("3e4162846b13dfe8fcd40540873f6afbe8777db3100135b351a2c09c50031461", snapshot.sha256());
        assertEquals(Datasets.read(file), snapshot.cases());
        snapshot.verifySha256(snapshot.sha256().toUpperCase(java.util.Locale.ROOT));
        Files.writeString(file, "id\r\none\r\n");
        var changed = Datasets.readSnapshot(file);
        assertEquals(snapshot.cases(), changed.cases());
        assertNotEquals(snapshot.sha256(), changed.sha256());
        assertThrows(IllegalArgumentException.class, () -> changed.verifySha256(snapshot.sha256()));
        assertThrows(IllegalArgumentException.class, () -> snapshot.verifySha256("invalid"));
        assertEquals("one", snapshot.cases().getFirst().id());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.cases().clear());
    }

    @Test void supportsEveryExistingDatasetFormat() throws Exception {
        for (String extension : new String[] {"json", "jsonl", "ndjson", "csv"}) {
            String body = extension.equals("json") ? "[{\"id\":\"one\"}]"
                    : extension.equals("csv") ? "id\none\n" : "{\"id\":\"one\"}";
            Path file = dir.resolve("cases." + extension);
            Files.writeString(file, body);
            var snapshot = Datasets.readSnapshot(file);
            assertEquals(64, snapshot.sha256().length());
            assertEquals("one", snapshot.cases().getFirst().id());
        }
    }

    @Test void malformedUtf8IsStillRejected() throws Exception {
        Path file = dir.resolve("cases.csv");
        Files.write(file, new byte[] {(byte) 0xff});
        assertThrows(java.io.IOException.class, () -> Datasets.readSnapshot(file));
    }

    @Test void metadataCannotInjectMarkdownOrHtml() throws Exception {
        Path file = dir.resolve("cases.csv");
        Files.writeString(file, "id\none\n");
        String report = Datasets.readSnapshot(file).toMarkdown("<script>|[link](bad)\nnext", "v1");
        assertFalse(report.contains("<script>"));
        assertFalse(report.contains("[link]"));
        assertTrue(report.contains("&#124;"));
        assertTrue(report.contains("v1"));
        assertEquals(3, report.lines().count());
    }
}
