package edu.sjsu.cmpe202.analyzer.output;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Output strategy consuming already calculated reports. */
public interface ReportWriter {
    void write(Path outdir, List<Report> reports) throws IOException;
}
