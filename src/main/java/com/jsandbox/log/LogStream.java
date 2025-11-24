package com.jsandbox.log;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/**
 * Line-buffering log stream suitable for streaming delivery.
 */
public final class LogStream implements AutoCloseable {
    private static final int MAX_QUEUE = 1024;
    private final BlockingQueue<String> queue = new ArrayBlockingQueue<>(MAX_QUEUE);
    private final LineBufferOutputStream lineBufferStream = new LineBufferOutputStream(queue);
    private final PrintStream printStream = new PrintStream(lineBufferStream, true, StandardCharsets.UTF_8);

    public PrintStream asPrintStream() {
        return printStream;
    }

    public List<String> drain() {
        List<String> lines = new ArrayList<>();
        queue.drainTo(lines);
        return lines;
    }

    @Override
    public void close() {
        printStream.close();
    }

    /**
     * OutputStream that buffers bytes into lines and publishes to a queue.
     */
    private static final class LineBufferOutputStream extends OutputStream {
        private final BlockingQueue<String> target;
        private final StringBuilder buffer = new StringBuilder();

        LineBufferOutputStream(BlockingQueue<String> target) {
            this.target = target;
        }

        @Override
        public synchronized void write(int b) throws IOException {
            char ch = (char) b;
            if (ch == '\n') {
                flushLine();
            } else if (ch != '\r') {
                buffer.append(ch);
            }
        }

        @Override
        public synchronized void write(byte[] b, int off, int len) {
            for (int i = off; i < off + len; i++) {
                char ch = (char) b[i];
                if (ch == '\n') {
                    flushLine();
                } else if (ch != '\r') {
                    buffer.append(ch);
                }
            }
        }

        private void flushLine() {
            if (buffer.length() == 0) {
                return;
            }
            if (!target.offer(buffer.toString())) {
                target.poll();
                target.offer(buffer.toString());
            }
            buffer.setLength(0);
        }
    }
}
