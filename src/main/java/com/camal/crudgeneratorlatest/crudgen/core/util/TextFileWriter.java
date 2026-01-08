package com.camal.crudgeneratorlatest.crudgen.core.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

public final class TextFileWriter {
    private TextFileWriter() {}

    public static void write(Path path, String content, boolean overwrite) throws IOException {
        Files.createDirectories(path.getParent());
        if (Files.exists(path) && !overwrite) return;
        Files.writeString(path, content, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }
}
