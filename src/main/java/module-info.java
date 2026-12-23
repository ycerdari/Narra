module io.github.ycerdari.narra {

    // JavaFX User Interface
    requires javafx.controls;
    requires javafx.fxml;

    // Database Connectivity
    requires java.sql;
    requires java.desktop;
    requires org.mariadb.jdbc;

    // FXML Controller Access
    opens io.github.ycerdari.narra.shell to javafx.fxml;
    opens io.github.ycerdari.narra.people to javafx.fxml;
    requires java.prefs;
    requires org.apache.pdfbox;
    requires org.apache.commons.logging;

    // Application Entry Point
    exports io.github.ycerdari.narra;

}