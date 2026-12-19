package org.kobol_lang.flow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JobDefinitionTest {

    @Test
    void jobContextCopiesParameters() {
        Map<String, String> input = new HashMap<String, String>();
        input.put("region", "eu");
        JobContext context = new JobContext("NightlyReport", input);

        input.put("region", "us");

        assertEquals("eu", context.getParameters().get("region"));
        assertEquals("fallback", context.parameter("missing", "fallback"));
    }

    @Test
    void jobContextParametersAreReadOnly() {
        JobContext context = new JobContext("NightlyReport", null);

        assertThrows(
            UnsupportedOperationException.class,
            () -> context.getParameters().put("x", "y")
        );
    }

    @Test
    void jobDefinitionRequiresHandler() {
        assertThrows(IllegalArgumentException.class, () -> new JobDefinition("NightlyReport", null));
    }
}
