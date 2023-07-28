package oap.tools.maven.deptree.processors.helpers;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

public class GitHelperTest {
    private RuntimeProcessExecutor executor = mock(RuntimeProcessExecutor.class);
    private Path directory = Path.of(".");

    @Test
    public void testEcho() throws IOException {
        String[] result = new String[1];

        new RuntimeProcessExecutor().runProcess(new String[] {"echo", "abc"},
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

    @Test
    public void testGitFetch() throws IOException {

        new GitHelper(executor).runGitFetch(directory);

        verify(executor).runProcess(eq(new String[] {"git", "fetch", "-p"}), eq(directory.toFile()), any(BiConsumer.class), anyString());
    }

    @Test
    public void testGitCheckoutBranch() throws IOException {

        new GitHelper(executor).runGitCheckoutBranch(directory, "o-ho-ho");

        verify(executor).runProcess(eq(new String[] {"git", "checkout", "o-ho-ho", "-f"}), eq(directory.toFile()), any(BiConsumer.class), anyString());
    }

    @Test
    public void testGitBranch() throws IOException {

        new GitHelper(executor).runGitBranch(directory, "o-ho-ho");

        verify(executor).runProcess(eq(new String[] {"git", "o-ho-ho"}), eq(directory.toFile()), any(BiConsumer.class), anyString());
    }

    @Test
    public void testGitDeleteBranch() throws IOException {

        new GitHelper(executor).runGitDeleteBranch(directory, "o-ho-ho");

        verify(executor).runProcess(eq(new String[] {"git", "branch", "-D", "o-ho-ho"}), eq(directory.toFile()), any(BiConsumer.class), anyString());
    }

    @Test
    public void testGitDeleteProtectedBranch() throws IOException {

        new GitHelper(executor).runGitDeleteBranch(directory, "master");

        verifyNoMoreInteractions(executor);
    }

    @Test
    public void testGitCreateBranch() throws IOException {

        new GitHelper(executor).runGitCreateBranch(directory, "o-ho-ho");

        verify(executor).runProcess(eq(new String[] {"git", "checkout", "-b", "o-ho-ho"}), eq(directory.toFile()), any(BiConsumer.class), anyString());
    }

    @Test
    public void testGitCommit() throws IOException {

        new GitHelper(executor).runGitCommit(directory, "RUOK?");

        verify(executor).runProcess(eq(new String[] {"git", "commit", "-a", "-m", "RUOK?"}), eq(directory.toFile()), any(BiConsumer.class), anyString());
    }

    @Test
    public void testGitPush() throws IOException {

        new GitHelper(executor).runGitPush(directory, "o-ho-ho");

        verify(executor).runProcess(eq(new String[] {"git", "push", "-u", "origin", "o-ho-ho"}), eq(directory.toFile()), any(BiConsumer.class), anyString());
    }
}
