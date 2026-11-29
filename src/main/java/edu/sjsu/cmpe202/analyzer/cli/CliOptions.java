package edu.sjsu.cmpe202.analyzer.cli;

import java.nio.file.Path;

/** Command-line paths. Relative paths are resolved against the current directory. */
public record CliOptions(Path file, Path outdir) {
    public static CliOptions parse(String[] args) {
        Path file = null;
        Path outdir = Path.of(".");
        boolean outputSeen = false;
        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            if (!option.equals("--file") && !option.equals("--outdir")) {
                throw new IllegalArgumentException("Unknown argument: " + option);
            }
            if (i + 1 == args.length || args[i + 1].startsWith("--") || args[i + 1].isBlank()) {
                throw new IllegalArgumentException("Missing value for " + option);
            }
            Path value = Path.of(args[++i]);
            if (option.equals("--file")) {
                if (file != null) throw new IllegalArgumentException("Duplicate --file argument");
                file = value;
            } else {
                if (outputSeen) throw new IllegalArgumentException("Duplicate --outdir argument");
                outdir = value;
                outputSeen = true;
            }
        }
        if (file == null) throw new IllegalArgumentException("Missing required --file argument");
        return new CliOptions(file, outdir);
    }
}
