import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws Exception {

        Set<String> builtins = Set.of(
                "echo",
                "exit",
                "type",
                "pwd"
        );

        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            String cmd = sc.nextLine();

            if (cmd.startsWith("exit")) {
                break;
            }

            else if (cmd.startsWith("echo ")) {
                System.out.println(cmd.substring(5));
            }

            else if (cmd.startsWith("type ")) {
                String target = cmd.substring(5);

                if (builtins.contains(target)) {
                    System.out.println(target + " is a shell builtin");
                } else {
                    String path = System.getenv("PATH");
                    String[] dirs = path.split(":");

                    boolean found = false;

                    for (String dir : dirs) {
                        Path candidate = Paths.get(dir, target);

                        if (Files.exists(candidate) && Files.isExecutable(candidate)) {
                            System.out.println(target + " is " + candidate);
                            found = true;
                            break;
                        }
                    }

                    if (!found) {
                        System.out.println(target + ": not found");
                    }
                }
            }else if(cmd.startsWith("pwd ")) {
                System.out.println(System.getProperty("user.dir"));
            }

            else {
                String[] parts = cmd.split(" ");

                String path = System.getenv("PATH");
                String[] dirs = path.split(":");

                Path executable = null;

                for (String dir : dirs) {
                    Path candidate = Paths.get(dir, parts[0]);

                    if (Files.exists(candidate) && Files.isExecutable(candidate)) {
                        executable = candidate;
                        break;
                    }
                }

                if (executable == null) {
                    System.out.println(parts[0] + ": command not found");
                    continue;
                }

                ProcessBuilder pb = new ProcessBuilder(parts);

                // Run from the directory containing the executable
                pb.directory(executable.getParent().toFile());

                Process process = pb.start();

                process.getInputStream().transferTo(System.out);
                process.waitFor();
            }
        }
    }
}