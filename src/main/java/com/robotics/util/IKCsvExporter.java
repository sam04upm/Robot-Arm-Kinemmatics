package com.robotics.util;

import com.robotics.ga.GAResult;
import com.robotics.ga.GenerationResult;
import com.robotics.service.IKRunRequest;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Full-precision results; replace the destination only after the complete file is written. */
public final class IKCsvExporter {

    private IKCsvExporter() { }

    public static void write(Path destination, IKRunRequest request, GAResult result, long elapsedNanos)
            throws IOException {
        // Check before any filesystem work, including the JDK's temporary-name initialization.
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedIOException("CSV export cancelled.");
        }
        Path absolute = destination.toAbsolutePath();
        Path temporary = Files.createTempFile(absolute.getParent(), "ik-export-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                writer.write("generation,q1_degrees,q2_degrees,end_x,end_y,error,a1,a2,target_x,target_y,seed,status,elapsed_ms\n");
                for (GenerationResult g : result.history()) {
                    if (Thread.currentThread().isInterrupted()) {
                        throw new InterruptedIOException("CSV export cancelled.");
                    }
                    writer.write(g.generation() + "," + g.q1() + "," + g.q2() + ","
                            + g.endEffectorX() + "," + g.endEffectorY() + "," + g.error() + ","
                            + request.a1() + "," + request.a2() + "," + request.targetX() + "," + request.targetY() + ","
                            + result.randomSeed() + "," + result.status() + "," + elapsedNanos / 1_000_000.0 + "\n");
                }
            }
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedIOException("CSV export cancelled.");
            }
            try {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
