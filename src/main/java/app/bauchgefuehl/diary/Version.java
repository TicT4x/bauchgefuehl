package app.bauchgefuehl.diary;

final class Version {
    static boolean newer(String candidate,String current){
        String[] a=candidate.split("[.]"),b=current.split("[.]");
        if(a.length!=3||b.length!=3)return false;
        for(int i=0;i<3;i++){
            int diff=Integer.compare(Integer.parseInt(a[i]),Integer.parseInt(b[i]));
            if(diff!=0)return diff>0;
        }
        return false;
    }
}
