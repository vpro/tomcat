import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

import javax.management.*;
import javax.management.remote.JMXConnector;
import javax.management.remote.JMXConnectorFactory;
import javax.management.remote.JMXServiceURL;

/**
 * 'jcmd over JMX'. The image is JRE only, so there is no jcmd/jstack. The JVM does expose all diagnostic commands via the
 * {@code com.sun.management:type=DiagnosticCommand} MBean though, and this invokes them by their jcmd name, with jcmd arguments.
 * <p>
 * In the container use the wrapper {@code jmxcmd} (in /scripts, on the PATH), which determines the JMX port itself:
 * <pre>
 *   jmxcmd help
 *   jmxcmd Thread.print
 *   jmxcmd Thread.dump_to_file -format=json /data/threads.json     # including virtual threads
 *   jmxcmd GC.heap_info
 * </pre>
 * Or from outside, with a local JDK and a port-forward:
 * <pre>
 *   oc port-forward media-0 3000:3000 &amp;
 *   java JmxCmd.java localhost:3000 Thread.print
 * </pre>
 * Note that file arguments (like of Thread.dump_to_file) are files of the remote JVM.
 * <p>
 * Compiled with {@code make JmxCmd.class} (the JRE in the image can't compile).
 */
public class JmxCmd {

    static final ObjectName DIAGNOSTIC_COMMAND;
    static {
        try {
            DIAGNOSTIC_COMMAND = new ObjectName("com.sun.management:type=DiagnosticCommand");
        } catch (MalformedObjectNameException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: JmxCmd <host:port> [<jcmd command> [<arguments>...]]   (without command: list the commands)");
            System.exit(1);
        }
        final JMXServiceURL url = new JMXServiceURL("service:jmx:rmi:///jndi/rmi://" + args[0] + "/jmxrmi");
        try (JMXConnector connector = JMXConnectorFactory.connect(url, Map.of())) {
            final MBeanServerConnection connection = connector.getMBeanServerConnection();
            final Map<String, MBeanOperationInfo> commands = commands(connection);
            if (args.length == 1) {
                commands.forEach((name, info) -> System.out.println(name + "\t" + info.getDescription()));
                return;
            }
            final String command = args[1];
            final MBeanOperationInfo operation = commands.get(command);
            if (operation == null) {
                System.err.println("Unknown command " + command + ". Known: " + commands.keySet());
                System.exit(2);
            }
            final String[] commandArgs = Arrays.copyOfRange(args, 2, args.length);
            final Object result;
            if (operation.getSignature().length == 0) {
                if (commandArgs.length > 0) {
                    System.err.println(command + " takes no arguments");
                    System.exit(2);
                }
                result = connection.invoke(DIAGNOSTIC_COMMAND, operation.getName(), new Object[0], new String[0]);
            } else {
                result = connection.invoke(DIAGNOSTIC_COMMAND, operation.getName(), new Object[]{commandArgs}, new String[]{String[].class.getName()});
            }
            if (result != null) {
                System.out.print(result);
            }
        }
    }

    /**
     * The available diagnostic commands, by their jcmd name (e.g. 'Thread.print' for the operation 'threadPrint').
     */
    static Map<String, MBeanOperationInfo> commands(MBeanServerConnection connection) throws Exception {
        final Map<String, MBeanOperationInfo> result = new TreeMap<>();
        for (MBeanOperationInfo operation : connection.getMBeanInfo(DIAGNOSTIC_COMMAND).getOperations()) {
            final Object name = operation.getDescriptor().getFieldValue("dcmd.name");
            result.put(name == null ? operation.getName() : name.toString(), operation);
        }
        return result;
    }
}
