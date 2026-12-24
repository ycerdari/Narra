package io.github.ycerdari.narra;

import io.github.ycerdari.narra.pilot.Recovery;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.stage.FileChooser;

/** Classpath launcher for the Windows runtime. Recovery also works when MariaDB is offline. */
public final class DesktopLauncher {
    public static void main(String[] args){
        if(args.length==0){NarraApplication.main(args);return;}
        if(!args[0].equals("--recover"))throw new IllegalArgumentException("Unknown launch mode.");
        Platform.startup(()->{
            try{
                var picker=new FileChooser();
                picker.setTitle("Narra • Select an encrypted backup");
                var source=picker.showOpenDialog(null);
                if(source==null)return;
                picker.setTitle("Save sensitive SQL for an empty recovery database");
                picker.setInitialFileName("Narra-recovery.sql");
                var target=picker.showSaveDialog(null);
                if(target==null)return;
                Recovery.recover(source.toPath(),target.toPath());
                new Alert(Alert.AlertType.INFORMATION,"SQL recovered. Restore into a separate empty database.").showAndWait();
            }catch(RuntimeException ex){
                new Alert(Alert.AlertType.ERROR,"Recovery failed. Check the archive, original Windows profile, pilot.key and output path.").showAndWait();
            }finally{Platform.exit();}
        });
    }
}
