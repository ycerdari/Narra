Unicode true
RequestExecutionLevel user
Name "Narra Laptop Pilot"
OutFile "Narra-Setup-x64.exe"
InstallDir "$LOCALAPPDATA\Programs\NarraPilot"
Icon "Narra.ico"
UninstallIcon "Narra.ico"
SetCompressor /SOLID lzma
!include "MUI2.nsh"
!include "x64.nsh"
!define MUI_ICON "Narra.ico"
!define MUI_UNICON "Narra.ico"
!insertmacro MUI_PAGE_WELCOME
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
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NarraPilot" "UninstallString" '"$INSTDIR\Uninstall.exe"'
SectionEnd
Section "Uninstall"
  Delete "$DESKTOP\Narra.lnk"
  Delete "$SMPROGRAMS\Narra.lnk"
  Delete "$SMPROGRAMS\Narra Recovery.lnk"
  Delete "$INSTDIR\Narra.exe"
  Delete "$INSTDIR\README.md"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  RMDir "$INSTDIR"
  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\NarraPilot"
SectionEnd
