package oap.tools.maven.deptree.processors.helpers;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

public class GitHelperTest {
    @Test
    public void testEcho() throws IOException {
        String[] result = new String[1];
        RuntimeProcessExecutor.runProcess(new String[] {"echo", "abc"},
                Path.of(".").toFile(),
                (process, message) -> {
                    String text = new BufferedReader(new InputStreamReader(process.getInputStream(), UTF_8))
                            .lines()
                            .collect(Collectors.joining("\n"));
                    result[0] = text;
                },
                null
                );

        assertThat(result).hasSize(1);
        assertThat(result[0]).isEqualTo("abc");
    }
}
