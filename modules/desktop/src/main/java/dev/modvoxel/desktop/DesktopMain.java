package dev.modvoxel.desktop;

import dev.modvoxel.client.audio.AudioSelfTest;
import dev.modvoxel.desktop.config.ClientOptions;
import dev.modvoxel.desktop.session.ClientSession;
import dev.modvoxel.render.RenderException;

import java.io.PrintStream;
import java.util.List;

/** GPU 支持的桌面客户端的命令行入口点。 */
public final class DesktopMain {

    private DesktopMain() {
    }

    public static void main(String[] args) {
        int exitCode = run(args, System.out, System.err);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (List.of(args).contains("--help") || List.of(args).contains("-h")) {
            out.println(ClientOptions.usage());
            return 0;
        }
        ClientOptions options;
        try {
            options = ClientOptions.parse(args);
        } catch (IllegalArgumentException invalid) {
            err.println(invalid.getMessage());
            err.println(ClientOptions.usage());
            return 2;
        }
        if (options.audioTest()) {
            AudioSelfTest.Result result = AudioSelfTest.run();
            for (String line : result.lines()) {
                out.println(line);
            }
            if (options.audioExport() != null) {
                for (String line : AudioSelfTest.exportEvidence(options.audioExport())) {
                    out.println("AUDIO-EXPORT " + line);
                }
                out.println("AUDIO-EXPORT dir=" + options.audioExport().toAbsolutePath());
            }
            return result.passed() ? 0 : 1;
        }
        ClientSession session = null;
        try {
            session = ClientSession.open(options);
            session.run();
            return 0;
        } catch (RenderException failure) {
            err.println("Render error: " + failure.getMessage());
            if (failure.getCause() != null && failure.getCause().getMessage() != null) {
                err.println("Caused by: " + failure.getCause().getMessage());
            }
            return 1;
        } catch (RuntimeException | Error failure) {
            err.println("Fatal client error: " + failure);
            failure.printStackTrace(err);
            return 1;
        } finally {
            if (session != null) {
                try {
                    session.close();
                } catch (RuntimeException closeError) {
                    err.println("Shutdown error: " + closeError);
                }
            }
        }
    }
}
