package ai.h2o.autoviz.server;

import com.sun.net.httpserver.HttpServer;
import org.apache.commons.cli.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

public class Server {
    private static final String DEFAULT_HOSTNAME = "127.0.0.1";
    private static final int        DEFAULT_PORT = 12346;
    private static final int             BACKLOG = 500;
    private static final long     DEFAULT_TIMEOUT = 30 * 60 * 1000; // 30 minutes
    private static final long   DEFAULT_DROP_SIZE = 0;

    public static void main(final String... args) throws IOException {
        Options options = new Options();

        Option version = new Option("v", "version", false, "A:toviz version");
        options.addOption(version);

        Option help = new Option("h", "help", false, "Help");
        options.addOption(help);

        Option address = new Option("a", "address", true, "Server address");
        options.addOption(address);

        Option portOpt = new Option("p", "port", true, "Server port");
        options.addOption(portOpt);

        Option timeoutOpt = new Option("t", "timeout", true, "Request timeout in milliseconds");
        options.addOption(timeoutOpt);

        Option dropOpt = new Option("d", "drop", true, "Drop graphics larger than specified number of bytes. 0 to disable dropping");
        options.addOption(dropOpt);

        CommandLineParser parser = new DefaultParser();
        HelpFormatter formatter = new HelpFormatter();
        CommandLine cmd;

        try {
            cmd = parser.parse(options, args);

            if (cmd.hasOption("v")) {
                Package pkg = Server.class.getPackage();
                System.out.println(pkg.getImplementationTitle());
                System.out.println("Version (" + pkg.getImplementationVersion() + ")");
                System.out.println("Vendor (" + pkg.getImplementationVendor() + ")");
                return;
            }

            if (cmd.hasOption("h")) {
                formatter.printHelp("java -jar autoviz.jar [-option value]", options);
                return;
            }

            String hostname = cmd.getOptionValue("a", DEFAULT_HOSTNAME);
            int port = Integer.parseInt(cmd.getOptionValue("p", String.valueOf(DEFAULT_PORT)));
            long timeout = Long.parseLong(cmd.getOptionValue("t", String.valueOf(DEFAULT_TIMEOUT)));
            long dropSize = Long.parseLong(cmd.getOptionValue("d", String.valueOf(DEFAULT_DROP_SIZE)));

            final HttpServer server = HttpServer.create(new InetSocketAddress(hostname, port), BACKLOG);
            server.createContext("/", new RequestHandler(timeout, dropSize));

            server.setExecutor(Executors.newCachedThreadPool());

            server.start();
            System.out.println("Autoviz listening on: " + hostname + ":" + port);
        } catch (ParseException e) {
            System.out.println(e.getMessage());
            formatter.printHelp("utility-name", options);

            System.exit(1);
        }
    }
}
