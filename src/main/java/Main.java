import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Scanner;
import java.util.Set;
import org.jline.reader.EndOfFileException;
import org.jline.reader.UserInterruptException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.reader.ParsedLine;
import org.jline.reader.EndOfFileException;
import org.jline.reader.UserInterruptException;
import java.util.List;

public class Main {
    private static String parseSingleQuotedEcho(String input) {
        StringBuilder result = new StringBuilder();
        boolean inQuotes = false;
        boolean previousWasSpace = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (c == '\'') {
                inQuotes = !inQuotes;
                continue;
            }

            if (!inQuotes && Character.isWhitespace(c)) {
                if (!previousWasSpace) {
                    result.append(' ');
                    previousWasSpace = true;
                }
            } else {
                result.append(c);
                previousWasSpace = false;
            }
        }

        return result.toString().trim();
    }

    private static String[] parseArguments(String command) {
        java.util.List<String> args = new java.util.ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean escaping = false;

        for (int i = 0; i < command.length(); i++) {
            char c = command.charAt(i);

            if (escaping) {
                current.append(c);
                escaping = false;
                continue;
            }

            if (c == '\\') {
                if (inSingleQuotes) {
                    current.append(c);
                    continue;
                }

                if (inDoubleQuotes) {
                    if (i + 1 < command.length()) {
                        char next = command.charAt(i + 1);

                        if (next == '"' || next == '\\' || next == '$' || next == '`') {
                            current.append(next);
                            i++;
                            continue;
                        }
                    }

                    current.append('\\');
                    continue;
                }

                escaping = true;
                continue;
            }

            if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
                continue;
            }

            if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
                continue;
            }

            if (Character.isWhitespace(c) && !inSingleQuotes && !inDoubleQuotes) {
                if (current.length() > 0) {
                    args.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }

        if (current.length() > 0) {
            args.add(current.toString());
        }

        return args.toArray(new String[0]);
    }

    public static void main(String[] args) throws Exception {

        Set<String> builtins = Set.of(
                "echo",
                "exit",
                "type",
                "pwd",
                "cd",
                "jobs");

        Scanner sc = new Scanner(System.in);

        LineReader reader = LineReaderBuilder.builder()
                .completer(new Completer() {
                    @Override
                    public void complete(org.jline.reader.LineReader r, ParsedLine line, List<Candidate> candidates) {
                        if (line.wordIndex() != 0) {
                            return;
                        }

                        String word = line.word();

                        for (String builtin : builtins) {
                            if (builtin.startsWith(word)) {
                                candidates.add(new Candidate(builtin));
                            }
                        }

                        String pathEnv = System.getenv("PATH");
                        if (pathEnv != null) {
                            for (String dir : pathEnv.split(":")) {
                                try {
                                    Path p = Paths.get(dir);
                                    if (!Files.exists(p)) {
                                        continue;
                                    }

                                    Files.list(p)
                                            .filter(Files::isExecutable)
                                            .map(x -> x.getFileName().toString())
                                            .filter(name -> name.startsWith(word))
                                            .distinct()
                                            .forEach(name -> candidates.add(new Candidate(name)));
                                } catch (Exception ignored) {
                                }
                            }
                        }
                    }
                })
                .build();

        Path currentDirectory = Paths.get(System.getProperty("user.dir"));

        while (true) {
            String cmd;
            try {
                cmd = reader.readLine("$ ");
            } catch (UserInterruptException e) {
                continue;
            } catch (EndOfFileException e) {
                break;
            }

            String redirectFile = null;
            boolean redirectStdout = false;
            boolean appendStdout = false;

            String stderrFile = null;
            boolean redirectStderr = false;
            boolean appendStderr = false;

            String[] redirectTokens = parseArguments(cmd);
            for (int i = 0; i < redirectTokens.length; i++) {
                if ((redirectTokens[i].equals(">") || redirectTokens[i].equals("1>"))
                        && i + 1 < redirectTokens.length) {
                    redirectStdout = true;
                    appendStdout = false;
                    redirectFile = redirectTokens[i + 1];
                }

                if ((redirectTokens[i].equals(">>") || redirectTokens[i].equals("1>>"))
                        && i + 1 < redirectTokens.length) {
                    redirectStdout = true;
                    appendStdout = true;
                    redirectFile = redirectTokens[i + 1];
                }

                if (redirectTokens[i].equals("2>") && i + 1 < redirectTokens.length) {
                    redirectStderr = true;
                    appendStderr = false;
                    stderrFile = redirectTokens[i + 1];
                }

                if (redirectTokens[i].equals("2>>") && i + 1 < redirectTokens.length) {
                    redirectStderr = true;
                    appendStderr = true;
                    stderrFile = redirectTokens[i + 1];
                }
            }

            if (cmd.trim().equals("exit") || cmd.trim().equals("exit 0")) {
                break;
            }

            else if (cmd.startsWith("echo ")) {
                String[] echoArgs = parseArguments(cmd);

                int echoEnd = echoArgs.length;
                for (int i = 1; i < echoArgs.length; i++) {
                    String token = echoArgs[i];

                    if (token.equals(">") || token.equals("1>") || token.equals("2>")
                            || token.equals(">>") || token.equals("1>>") || token.equals("2>>")) {
                        echoEnd = i;
                        break;
                    }
                }

                StringBuilder out = new StringBuilder();
                for (int i = 1; i < echoEnd; i++) {
                    if (i > 1)
                        out.append(" ");
                    out.append(echoArgs[i]);
                }

                if (redirectStderr) {
                    if (appendStderr) {
                        Files.writeString(
                                currentDirectory.resolve(stderrFile),
                                "",
                                java.nio.file.StandardOpenOption.CREATE,
                                java.nio.file.StandardOpenOption.APPEND);
                    } else {
                        Files.writeString(currentDirectory.resolve(stderrFile), "");
                    }
                    System.out.println(out);
                    continue;
                }

                if (redirectStdout) {
                    if (appendStdout) {
                        java.nio.file.Files.writeString(
                                currentDirectory.resolve(redirectFile),
                                out.toString() + System.lineSeparator(),
                                java.nio.file.StandardOpenOption.CREATE,
                                java.nio.file.StandardOpenOption.APPEND);
                    } else {
                        java.nio.file.Files.writeString(
                                currentDirectory.resolve(redirectFile),
                                out.toString() + System.lineSeparator());
                    }
                } else {
                    System.out.println(out);
                }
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
            }

            else if (cmd.equals("pwd")) {
                System.out.println(currentDirectory);
            }

            else if (cmd.equals("jobs")) {
                continue;
            }

            else if (cmd.startsWith("cd ")) {
                String target = cmd.substring(3).trim();
                if (target.equals("~")) {
                    target = System.getenv("HOME");
                }

                Path newPath;

                if (Paths.get(target).isAbsolute()) {
                    newPath = Paths.get(target);
                } else {
                    newPath = currentDirectory.resolve(target);
                }

                newPath = newPath.normalize();

                if (Files.exists(newPath) && Files.isDirectory(newPath)) {
                    currentDirectory = newPath;
                } else {
                    System.out.println("cd: " + target + ": No such file or directory");
                }
            }

            else {
                String[] parsed = parseArguments(cmd);
                int commandLength = parsed.length;

                for (int i = 0; i < parsed.length; i++) {
                    String token = parsed[i];
                    if (token.equals(">") || token.equals("1>") || token.equals("2>")
                            || token.equals(">>") || token.equals("1>>") || token.equals("2>>")) {
                        commandLength = i;
                        break;
                    }
                }

                String[] parts = java.util.Arrays.copyOfRange(parsed, 0, commandLength);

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
                if (redirectStdout) {
                    if (appendStdout) {
                        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(
                                currentDirectory.resolve(redirectFile).toFile()));
                    } else {
                        pb.redirectOutput(currentDirectory.resolve(redirectFile).toFile());
                    }
                }

                if (redirectStderr) {
                    if (appendStderr) {
                        pb.redirectError(ProcessBuilder.Redirect.appendTo(
                                currentDirectory.resolve(stderrFile).toFile()));
                    } else {
                        pb.redirectError(currentDirectory.resolve(stderrFile).toFile());
                    }
                } else {
                    pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                }

                pb.directory(currentDirectory.toFile());

                Process process = pb.start();

                process.getInputStream().transferTo(System.out);
                process.waitFor();
            }
        }
    }
}