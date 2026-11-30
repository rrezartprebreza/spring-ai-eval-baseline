package io.github.rrezartprebreza.evalbaseline.springai;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class RecordingValidationTest {

    @org.junit.jupiter.api.io.TempDir java.nio.file.Path dir;
    @Test void damagedRecordingsFailWithFileContext() throws Exception {
        var replay = new RecordingChatModel(null, dir, EvalMode.REPLAY);
        var prompt = new org.springframework.ai.chat.prompt.Prompt("q");
        var file = replay.fileFor(RecordingChatModel.keyOf(prompt));
        for (String body : new String[] {"null", "{}",
                "{\"prompt\":\"USER: q\\n\",\"responses\":[null]}",
                "{\"prompt\":\"USER: q\\n\",\"responses\":[\"a\"],\"usages\":[]}",
                "{\"prompt\":\"USER: q\\n\",\"responses\":[\"a\"],\"usages\":[{\"promptTokens\":-1}]}"}) {
            java.nio.file.Files.writeString(file, body);
            var error = assertThrows(java.io.UncheckedIOException.class, () -> replay.call(prompt));
            assertTrue(error.getMessage().contains(file.toString()));
        }
    }
    @Test void copiedCassetteCannotReplayForAnotherPrompt() throws Exception {
        var real = new RecordingChatModelTest.CountingModel();
        var recorder = new RecordingChatModel(real, dir, EvalMode.RECORD);
        var a = new org.springframework.ai.chat.prompt.Prompt("a");
        var b = new org.springframework.ai.chat.prompt.Prompt("b");
        recorder.call(a);
        java.nio.file.Files.copy(recorder.fileFor(RecordingChatModel.keyOf(a)), recorder.fileFor(RecordingChatModel.keyOf(b)));
        var replay = new RecordingChatModel(null, dir, EvalMode.REPLAY);
        assertThrows(IllegalStateException.class, () -> replay.call(b));
        assertEquals(1, real.calls.get());
    }
    @Test void rejectsInvalidPricesCountsAndOverflow() {
        for (double v : new double[] {Double.NaN, Double.POSITIVE_INFINITY, -1}) {
            assertThrows(IllegalArgumentException.class, () -> new TokenPrices(v, 1));
            assertThrows(IllegalArgumentException.class, () -> new TokenPrices(1, v));
        }
        var prices = new TokenPrices(2, 4);
        assertThrows(IllegalArgumentException.class, () -> prices.cost(-1, 1));
        assertEquals(0, prices.cost(null, null));
        assertEquals(0.006, prices.cost(1000, 1000), 1e-12);
        assertThrows(IllegalArgumentException.class, () -> new TokenPrices(Double.MAX_VALUE, 0).cost(Integer.MAX_VALUE, 0));
    }

}
