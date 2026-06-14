import java.util.Scanner;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        Set<String> builtins=Set.of(
                "echo","exit","type"
        );
        Scanner sc = new Scanner(System.in);
        while(true) {
            System.out.print("$ ");
            String cmd = sc.nextLine();
            if(cmd.equals("exit"))break;
            else if(cmd.startsWith("echo")) {
                System.out.println(cmd.substring(5));
            }else if(cmd.startsWith("type")) {
                String target=cmd.substring(5);
                if(builtins.contains(target)) {
                    System.out.println(target+" is a shell builtin");
                }else{
                    System.out.println(target+": not found");
                }
            }
            else System.out.println(cmd + ": command not found");
        }
    }
}
