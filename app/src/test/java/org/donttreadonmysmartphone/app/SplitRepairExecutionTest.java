package org.donttreadonmysmartphone.app;

import org.junit.Test;
import static org.junit.Assert.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

public class SplitRepairExecutionTest {
    private static void writeText(Path path, String text) throws java.io.IOException {
        Files.write(path, text.getBytes(StandardCharsets.UTF_8));
    }
    private static String readText(Path path) throws java.io.IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private String simulate(String oldA,String oldB,boolean failB) throws Exception {
        Path dir=Files.createTempDirectory("dtoms-flags-");
        try {
            writeText(dir.resolve("force_resizable_activities"),oldA);
            writeText(dir.resolve("enable_non_resizable_multi_window"),oldB);
            Path settings=dir.resolve("settings");
            writeText(settings, """
                    #!/bin/sh
                    target="$MOCK_STATE/$3"
                    case "$1" in
                      get) cat "$target"; echo ;;
                      put)
                        if [ "$MOCK_FAIL_B" = yes ] && [ "$3" = enable_non_resizable_multi_window ] && [ "$4" = 1 ]; then exit 1; fi
                        printf '%%s' "$4" > "$target" ;;
                      delete) printf null > "$target" ;;
                      *) exit 1 ;;
                    esac
                    """.replace("%%s","%s"));
            settings.toFile().setExecutable(true);
            ProcessBuilder pb=new ProcessBuilder("sh","-c",SplitRepairCommand.verifiedFlags());
            pb.environment().put("PATH",dir+":"+System.getenv("PATH"));
            pb.environment().put("MOCK_STATE",dir.toString());
            pb.environment().put("MOCK_FAIL_B",failB?"yes":"no");
            pb.redirectErrorStream(true);
            Process proc=pb.start();
            if(!proc.waitFor(10,TimeUnit.SECONDS)){proc.destroyForcibly();fail("timeout");}
            return "exit="+proc.exitValue()+" A="+readText(dir.resolve("force_resizable_activities"))
                +" B="+readText(dir.resolve("enable_non_resizable_multi_window"))+"\n"
                +new String(proc.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
        } finally {
            for(String path:new String[]{"settings","force_resizable_activities","enable_non_resizable_multi_window"}) Files.deleteIfExists(dir.resolve(path));
            Files.deleteIfExists(dir);
        }
    }
    @Test public void successVerifiesBothFlags() throws Exception {
        String result=simulate("null","0",false);
        assertTrue(result.startsWith("exit=0 A=1 B=1"));
        assertTrue(result.contains("FLAGS_VERIFICADAS"));
    }
    @Test public void secondWriteFailureRestoresAbsentAndExisting() throws Exception {
        String result=simulate("null","0",true);
        assertTrue(result.startsWith("exit=1 A=null B=0"));
        assertTrue(result.contains("ROLLBACK_VERIFICADO"));
    }
    @Test public void unknownPriorStateDoesNotMutate() throws Exception {
        String result=simulate("unknown","0",false);
        assertTrue(result.startsWith("exit=1 A=unknown B=0"));
    }
}
