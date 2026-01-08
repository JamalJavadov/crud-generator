package com.camal.crudgeneratorlatest.crudgen.core.util;

import com.squareup.javapoet.JavaFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.TRUNCATE_EXISTING;

public final class JavaFileWriter {

    private JavaFileWriter() {}

    public static void write(JavaFile javaFile, Path outRoot, boolean overwrite) throws IOException {
        String pkg = javaFile.packageName;
        String typeName = javaFile.typeSpec.name;

        Path pkgDir = outRoot.resolve(pkg.replace('.', '/'));
        Path filePath = pkgDir.resolve(typeName + ".java");

        if (Files.exists(filePath) && !overwrite) {
            System.out.println("↩️  Skip (exists): " + filePath);
            return;
        }

        Files.createDirectories(pkgDir);
        Files.writeString(filePath, javaFile.toString(), StandardCharsets.UTF_8, CREATE, TRUNCATE_EXISTING);
        System.out.println("✅ Wrote: " + filePath);
    }
}
