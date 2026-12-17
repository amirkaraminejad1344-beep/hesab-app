const { app, BrowserWindow, dialog, ipcMain } = require('electron');
const fs = require('fs').promises;
const path = require('path');

ipcMain.handle('backup:save', async (event, payload) => {
  if (!payload || typeof payload.dataBase64 !== 'string' || typeof payload.name !== 'string') {
    throw new Error('اطلاعات فایل پشتیبان نامعتبر است');
  }
  const result = await dialog.showSaveDialog(BrowserWindow.fromWebContents(event.sender), {
    title: 'انتخاب محل ذخیره پشتیبان',
    defaultPath: payload.name,
    buttonLabel: 'ذخیره'
  });
  if (result.canceled || !result.filePath) return { saved: false, canceled: true };
  const raw = payload.dataBase64.replace(/^data:[^,]*,/, '');
  await fs.writeFile(result.filePath, Buffer.from(raw, 'base64'));
  return { saved: true, filePath: result.filePath };
});

ipcMain.handle('app:quit', () => { app.quit(); return { closed: true }; });

function createWindow() {
  const win = new BrowserWindow({
    width: 1280,
    height: 850,
    minWidth: 900,
    minHeight: 650,
    autoHideMenuBar: true,
    icon: path.join(__dirname, '..', 'icon.ico'),
    backgroundColor: '#f5f7fa',
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      nodeIntegration: false,
      contextIsolation: true,
      sandbox: true
    }
  });
  win.loadFile(path.join(__dirname, '..', 'web', 'index.html'));
}
app.whenReady().then(() => {
  createWindow();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});
app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
