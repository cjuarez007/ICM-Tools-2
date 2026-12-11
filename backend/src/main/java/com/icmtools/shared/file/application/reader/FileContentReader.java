package com.icmtools.shared.file.application.reader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface FileContentReader {

    List<Object[]> read(Path file) throws IOException;

}