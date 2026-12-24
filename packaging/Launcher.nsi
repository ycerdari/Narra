Unicode true
VIProductVersion "1.0.0.0"
VIAddVersionKey "ProductName" "Narra"
VIAddVersionKey "ProductVersion" "1.0.0"
VIAddVersionKey "FileVersion" "1.0.0"
VIAddVersionKey "LegalCopyright" "Copyright 2026 Cyril Walter M. Custodio"
VIAddVersionKey "FileDescription" "Narra Launcher"
RequestExecutionLevel user
SilentInstall silent
Icon "Narra.ico"
OutFile "Narra.exe"
Name "Narra"
!include "FileFunc.nsh"
Section
  SetOutPath "$EXEDIR"
  ${GetParameters} $0
  StrCmp $0 "--recover" +2
  StrCpy $0 ""
  System::Call 'kernel32::SetEnvironmentVariableW(w "FLYWAY_PASSWORD",p 0)'
  System::Call 'kernel32::SetEnvironmentVariableW(w "FLYWAY_USER",p 0)'
  System::Call 'kernel32::SetEnvironmentVariableW(w "FLYWAY_URL",p 0)'
  System::Call 'kernel32::SetEnvironmentVariableW(w "NARRA_SETUP_TOKEN",p 0)'
  ClearErrors
  ExecWait '"$EXEDIR\runtime\bin\javaw.exe" -Djavafx.enablePreview=true --add-modules javafx.controls,javafx.fxml --enable-native-access=javafx.graphics -cp "$EXEDIR\app\*" io.github.ycerdari.narra.DesktopLauncher $0' $1
  IfErrors fail
  StrCmp $1 "0" done
  fail:
  MessageBox MB_ICONSTOP "Narra could not start. Check the installed runtime and your pilot configuration."
  SetErrorLevel 1
  done:
SectionEnd
