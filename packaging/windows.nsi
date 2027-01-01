Unicode true
ManifestDPIAware true
!include "MUI2.nsh"
!define NAME "Imperial Entertainment"
!define KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\ImperialEntertainment"
Name "${NAME}"
OutFile "${OUT}"
; No administrator needed: it installs for the person who runs it.
RequestExecutionLevel user
InstallDir "$LOCALAPPDATA\Programs\Imperial Entertainment"
SetCompressor /SOLID lzma
SetCompressorDictSize 64
BrandingText "${NAME} ${VERSION}"
VIProductVersion "${VERSION}.0"
VIAddVersionKey "ProductName" "${NAME}"
VIAddVersionKey "FileDescription" "${NAME} Setup"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "LegalCopyright" "GPL-3.0"
!define MUI_ICON "${ICON}"
!define MUI_UNICON "${ICON}"
!define MUI_FINISHPAGE_RUN "$INSTDIR\${NAME}.exe"
!define MUI_FINISHPAGE_RUN_TEXT "Open ${NAME}"
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_LICENSE "${LICENCE}"
!insertmacro MUI_PAGE_COMPONENTS
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "English"
Section "${NAME}" Main
  SectionIn RO
  nsExec::Exec 'taskkill /f /im "${NAME}.exe"'
  Pop $0
  Sleep 500
  ; libraries of an older version must not stay beside the new ones
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  SetOutPath "$INSTDIR"
  File /r "${APP}/*"
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  CreateShortcut "$SMPROGRAMS\${NAME}.lnk" "$INSTDIR\${NAME}.exe"
  WriteRegStr HKCU "${KEY}" "DisplayName" "${NAME}"
  WriteRegStr HKCU "${KEY}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${KEY}" "DisplayIcon" "$INSTDIR\${NAME}.exe"
  WriteRegStr HKCU "${KEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${KEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegStr HKCU "${KEY}" "QuietUninstallString" '"$INSTDIR\Uninstall.exe" /S'
  WriteRegDWORD HKCU "${KEY}" "NoModify" 1
  WriteRegDWORD HKCU "${KEY}" "NoRepair" 1
SectionEnd
Section "Shortcut on the desktop"
  ; An update does not bring back a shortcut that was removed.
  IfSilent 0 +2
  Return
  CreateShortcut "$DESKTOP\${NAME}.lnk" "$INSTDIR\${NAME}.exe"
SectionEnd
; An update from inside the app runs silently and opens the new version by itself.
Function .onInstSuccess
  IfSilent 0 +2
  Exec '"$INSTDIR\${NAME}.exe"'
FunctionEnd
Section "Uninstall"
  nsExec::Exec 'taskkill /f /im "${NAME}.exe"'
  Pop $0
  Sleep 500
  ; Only what Setup brought. The library and the downloaded music stay.
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  Delete "$INSTDIR\${NAME}.exe"
  Delete "$INSTDIR\${NAME}.ico"
  Delete "$INSTDIR\crash-*.txt"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"
  Delete "$SMPROGRAMS\${NAME}.lnk"
  Delete "$DESKTOP\${NAME}.lnk"
  DeleteRegKey HKCU "${KEY}"
SectionEnd
