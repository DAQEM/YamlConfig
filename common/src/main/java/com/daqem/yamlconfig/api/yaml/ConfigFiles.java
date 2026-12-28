package com.daqem.yamlconfig.api.yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;

/** UTF-8 file operations shared by documents and registered configs. */
public final class ConfigFiles {
    private ConfigFiles() {}

    /** Replace via a sibling temporary file. Fail without truncating the original if atomic moves are unsupported. */
    public static void writeAtomic(Path file, String text) throws IOException {
        Path target = file.toAbsolutePath().normalize();
        Path directory = target.getParent();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".yamlconfig-", ".tmp");
        try {
            Files.writeString(temporary, text);
            if (Files.exists(target) && Files.getFileAttributeView(target, PosixFileAttributeView.class) != null) {
                Files.setPosixFilePermissions(temporary, Files.getPosixFilePermissions(target));
            }
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
