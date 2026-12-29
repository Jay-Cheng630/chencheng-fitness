import subprocess,sys,shutil
from pathlib import Path
root=Path(__file__).resolve().parents[1]
subprocess.run([sys.executable,str(root/'scripts/make_icon.py')],check=True,cwd=root)
subprocess.run([sys.executable,'-m','PyInstaller','--noconfirm','--clean','--windowed','--onedir','--name','陈程健身','--icon',str(root/'assets/app.ico'),'--add-data',str(root/'assets')+';assets','--exclude-module','PySide6.QtWebEngineCore','--exclude-module','PySide6.QtWebEngineWidgets','--exclude-module','PySide6.QtPdf','--exclude-module','flask',str(root/'run.py')],check=True,cwd=root)
shutil.copy(root/'LICENSE',root/'dist/陈程健身/LICENSE.txt')
shutil.copytree(root/'assets/licenses',root/'dist/陈程健身/licenses',dirs_exist_ok=True)
(root/'dist/陈程健身/演示模式.bat').write_bytes('@echo off\r\ncd /d "%~dp0"\r\nstart "" "陈程健身.exe" --demo\r\n'.encode('gbk'))
(root/'dist/陈程健身/使用说明.txt').write_text('双击陈程健身.exe，首次创建管理员。数据保存在 %LOCALAPPDATA%\\ChenChengFitness。\n演示模式.bat 打开独立演示数据库。\n数据菜单可备份、恢复或导入旧版数据库。不要仅复制 EXE，请保留整个目录。\n',encoding='utf-8')
shutil.make_archive(str(root/'dist/ChenChengFitness-1.0.0-windows-x64'),'zip',root/'dist','陈程健身')
