module io.github.ycerdari.narra {

    // JavaFX User Interface
    requires javafx.controls;
    requires javafx.fxml;

    // Database Connectivity
    requires java.sql;
    requires org.mariadb.jdbc;

    // FXML Controller Access
    opens io.github.ycerdari.narra to javafx.fxml;

    // Application Entry Point
    exports io.github.ycerdari.narra;

}