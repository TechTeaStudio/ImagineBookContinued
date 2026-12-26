package io.github.jumperonjava.imaginebook.resolvers;

import java.io.IOException;

/** A download that failed for a reason already named. */
public class DownloadFailedException extends IOException {
    private final DownloadError error;

    public DownloadFailedException(DownloadError error) {
        super(error.describe());
        this.error = error;
    }

    public DownloadError error() {
        return error;
    }
}
