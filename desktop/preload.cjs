const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('desktopBridge', {
  saveFile: (payload) => ipcRenderer.invoke('backup:save', payload),
  quitApp: () => ipcRenderer.invoke('app:quit'),
  chooseAutoBackupFolder: () => ipcRenderer.invoke('autoBackup:chooseFolder'),
  writeAutoBackup: (payload) => ipcRenderer.invoke('autoBackup:write', payload)
});
