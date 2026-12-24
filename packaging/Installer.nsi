Unicode true
VIProductVersion "1.0.0.0"
VIAddVersionKey "ProductName" "Narra"
VIAddVersionKey "ProductVersion" "1.0.0"
VIAddVersionKey "FileVersion" "1.0.0"
VIAddVersionKey "LegalCopyright" "Copyright 2026 Cyril Walter M. Custodio"
VIAddVersionKey "FileDescription" "Narra Installer"
RequestExecutionLevel user
Name "Narra Laptop Pilot"
OutFile "Narra-Setup-x64.exe"
InstallDir "$LOCALAPPDATA\Programs\NarraPilot"
Icon "Narra.ico"
UninstallIcon "Narra.ico"
SetCompressor zlib
!include "MUI2.nsh"
!include "x64.nsh"
!define MUI_ICON "Narra.ico"
!define MUI_UNICON "Narra.ico"
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_LICENSE "LICENSE.md"
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "English"
Function .onInit
  ${IfNot} ${RunningX64}
    MessageBox MB_ICONSTOP "Narra requires 64-bit Windows."
    Abort
  ${EndIf}
FunctionEnd
Section
  SetOutPath "$INSTDIR"
  File "Narra.exe"
  File "LICENSE.md"
  File "SECURITY.md"
  File "THIRD-PARTY-NOTICES.md"
  File "CHANGELOG.md"
  File "README.md"
  SetOutPath "$INSTDIR\app"
  File "app\*.jar"
  SetOutPath "$INSTDIR\runtime"
  File /r "runtime\*"
  SetOutPath "$INSTDIR"
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  CreateShortcut "$DESKTOP\Narra.lnk" "$INSTDIR\Narra.exe"
  CreateShortcut "$SMPROGRAMS\Narra.lnk" "$INSTDIR\Narra.exe"
  CreateShortcut "$SMPROGRAMS\Narra Recovery.lnk" "$INSTDIR\Narra.exe" "--recover"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NarraPilot" "DisplayName" "Narra Laptop Pilot"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NarraPilot" "DisplayVersion" "1.0.0"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NarraPilot" "UninstallString" '"$INSTDIR\Uninstall.exe"'
SectionEnd
Section "Uninstall"
  Delete "$DESKTOP\Narra.lnk"
  Delete "$SMPROGRAMS\Narra.lnk"
  Delete "$SMPROGRAMS\Narra Recovery.lnk"
  Delete "$INSTDIR\Narra.exe"
  Delete "$INSTDIR\LICENSE.md"
  Delete "$INSTDIR\SECURITY.md"
  Delete "$INSTDIR\THIRD-PARTY-NOTICES.md"
  Delete "$INSTDIR\CHANGELOG.md"
  Delete "$INSTDIR\README.md"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  RMDir "$INSTDIR"
  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NarraPilot"
SectionEnd
