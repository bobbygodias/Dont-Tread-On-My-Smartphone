package org.donttreadonmysmartphone.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

public class MultiWindowLaunchCommandTest {
    private static void writeText(Path path, String text) throws java.io.IOException {
        Files.write(path, text.getBytes(StandardCharsets.UTF_8));
    }
    private static String readText(Path path) throws java.io.IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private String run(String sdk,String support,String fail) throws Exception {
        Path dir=Files.createTempDirectory("dtoms-window-");
        try {
            Path props=dir.resolve("getprop"), am=dir.resolve("am");
            writeText(props,"#!/bin/sh\necho "+sdk+"\n");
            writeText(am,"#!/bin/sh\nif [ \"$1\" = supports-split-screen-multi-window ]; then echo "+support+"; exit 0; fi\necho \"CALL:$*\"\n"+fail+"\nexit 0\n");
            props.toFile().setExecutable(true);am.toFile().setExecutable(true);
            ProcessBuilder pb=new ProcessBuilder("sh","-c",MultiWindowLaunchCommand.build("org.one/.Main","org.two/.Main"));
            pb.environment().put("PATH",dir+":"+System.getenv("PATH"));
            pb.redirectErrorStream(true);
            Process proc=pb.start();
            if(!proc.waitFor(10,TimeUnit.SECONDS)){proc.destroyForcibly();fail("timeout");}
            return "exit="+proc.exitValue()+"\n"+new String(proc.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
        } finally {
            Files.deleteIfExists(dir.resolve("am"));Files.deleteIfExists(dir.resolve("getprop"));Files.deleteIfExists(dir);
        }
    }
    @Test public void legacyOnlyOnSupportedVersions() throws Exception {
        String output=run("29","true","");
        assertTrue(output.contains("--windowingMode 3"));assertTrue(output.contains("--windowingMode 4"));
        assertTrue(output.startsWith("exit=0"));
    }
    @Test public void modernUsesAdjacentNotLegacyModes() throws Exception {
        String output=run("35","true","");
        assertTrue(output.contains("-f 0x10001000"));assertFalse(output.contains("--windowingMode"));
    }
    @Test public void unsupportedDoesNotLaunch() throws Exception {
        for(String sdk:new String[]{"26","31","35"}){
            String output=run(sdk,sdk.equals("35")?"false":"true","");
            assertTrue(output.startsWith("exit=2"));assertFalse(output.contains("CALL:"));
        }
    }
    @Test public void unknownCapabilityStops() throws Exception {
        String output=run("35","unknown","");
        assertTrue(output.startsWith("exit=2"));assertFalse(output.contains("CALL:"));
    }
    @Test public void failureStopsBeforeSecondApp() throws Exception {
        String output=run("35","true","exit 1");
        assertTrue(output.startsWith("exit=1"));assertFalse(output.contains("org.two"));
        assertFalse(output.contains("PEDIDOS_ENVIADOS"));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsShellInjection(){
        MultiWindowLaunchCommand.build("org.one/.Main; echo X","org.two/.Main");
    }
}
