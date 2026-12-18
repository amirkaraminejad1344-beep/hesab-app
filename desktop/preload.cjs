const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('desktopBridge', {
  saveFile: (payload) => ipcRenderer.invoke('backup:save', payload),
  getAutoBackupFolder: () => ipcRenderer.invoke('backup:auto-folder:get'),
  chooseAutoBackupFolder: () => ipcRenderer.invoke('backup:auto-folder:choose'),
  saveAutoBackup: (payload) => ipcRenderer.invoke('backup:auto-save', payload),
  quitApp: () => ipcRenderer.invoke('app:quit')
});
