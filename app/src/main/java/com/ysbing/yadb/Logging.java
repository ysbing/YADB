package com.ysbing.yadb;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Date;
import java.util.logging.ConsoleHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/** app_process 下没有 logging.properties，默认 root logger 无 handler，这里统一配置到 stderr */
public final class Logging {
    private static boolean initialized;

    private Logging() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        LogManager.getLogManager().reset();
        Logger root = Logger.getLogger("");
        root.setLevel(Level.INFO);
        ConsoleHandler handler = new ConsoleHandler();
        handler.setLevel(Level.INFO);
        handler.setFormatter(new Formatter() {
            @Override
            public String format(LogRecord record) {
                String thrown = "";
                if (record.getThrown() != null) {
                    StringWriter stringWriter = new StringWriter();
                    try (PrintWriter printWriter = new PrintWriter(stringWriter)) {
                        record.getThrown().printStackTrace(printWriter);
                    }
                    thrown = "\n" + stringWriter;
                }
                return String.format("[%1$tF %1$tT] [%2$s] %3$s%4$s%n",
                        new Date(record.getMillis()), record.getLevel().getName(),
                        formatMessage(record), thrown);
            }
        });
        root.addHandler(handler);
    }
}
