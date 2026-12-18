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


const autoBackupConfigPath = () => path.join(app.getPath('userData'), 'auto-backup-folder.json');
async function readAutoBackupFolder(){
  try{ const cfg = JSON.parse(await fs.readFile(autoBackupConfigPath(), 'utf8')); return typeof cfg.folder === 'string' ? cfg.folder : ''; }
  catch(e){ return ''; }
}
ipcMain.handle('autoBackup:chooseFolder', async (event) => {
  const result = await dialog.showOpenDialog(BrowserWindow.fromWebContents(event.sender), { title:'انتخاب پوشه پشتیبان خودکار', properties:['openDirectory','createDirectory'] });
  if(result.canceled || !result.filePaths || !result.filePaths[0]) return { selected:false, canceled:true };
  const folder = result.filePaths[0];
  await fs.mkdir(folder, {recursive:true});
  await fs.writeFile(autoBackupConfigPath(), JSON.stringify({folder}), 'utf8');
  return {selected:true};
});
ipcMain.handle('autoBackup:write', async (_event, payload) => {
  if(!payload || typeof payload.dataBase64 !== 'string' || typeof payload.name !== 'string') throw new Error('اطلاعات پشتیبان خودکار نامعتبر است');
  const folder = await readAutoBackupFolder();
  if(!folder) return {saved:false, reason:'folder-not-selected'};
  await fs.mkdir(folder, {recursive:true});
  const name = path.basename(payload.name).replace(/[^\w.\-]/g, '_');
  const raw = payload.dataBase64.replace(/^data:[^,]*,/, '');
  const target = path.join(folder, name);
  await fs.writeFile(target, Buffer.from(raw, 'base64'));
  const files = (await fs.readdir(folder)).filter(x => /^family-auto-backup-.*\.json$/i.test(x)).sort().reverse();
  for(const old of files.slice(3)) { try{ await fs.unlink(path.join(folder, old)); }catch(e){} }
  return {saved:true, fileName:name};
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
