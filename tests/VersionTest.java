package app.bauchgefuehl.diary;

public class VersionTest {
    public static void main(String[] args){
        if(!Version.newer("0.10.0","0.9.9")||!Version.newer("1.0.0","0.99.0")||
           !Version.newer("0.3.1","0.3.0")||Version.newer("0.3.0","0.3.0")||
           Version.newer("0.2.9","0.3.0"))throw new AssertionError();
        System.out.println("Version tests passed");
    }
}
