# 陈程健身

Windows 桌面程序，供前台登记会员、办理期限卡或次卡，以及查询到店打卡和线下实收记录。

从 [最新版本](https://github.com/Jay-Cheng630/chencheng-fitness/releases/latest) 下载 Windows ZIP，解压整个文件夹，双击 **陈程健身.exe**。无需安装 Python，也不需要浏览器。不要只复制 EXE，保留旁边的 `_internal` 目录。适用 Windows 10/11 x64。

首次打开时创建管理员账号，密码至少8位，没有预设账号。登录后在“会员”中新增或搜索会员，选中一行即可办卡、续费或打卡。演示模式使用包内的 `演示模式.bat`，窗口会标明“演示数据”，并生成12名虚构会员；演示账号同样首次自行创建。

![桌面首页（虚构演示数据）](assets/screenshot.png)

数据保存在 `%LOCALAPPDATA%\ChenChengFitness\`：正式库 `data/fitness.db`，演示库 `data/demo.db`，日志在 `logs`，本地运行锁在 `config`。更换程序包不会覆盖数据库。“数据”菜单可打开目录、备份及恢复数据库。恢复前校验文件并自动保存当前库到 `backups`，随后重新登录。旧网页版本的数据库可经同一入口导入，建议先备份原文件。

开始日计为第一天，有效 N 天的到期日为开始日加 N−1 天，到期当天可用。业务日期按上海时间计算。期限卡每卡每天一次，次卡每次扣一次，60秒内重复打卡会被拦截。停用会员不能办卡或打卡，也不会延长卡有效期。续费生成独立新卡，历史套餐信息保留；金额差异与有效期重叠需核对确认。实收及支付方式仅作线下登记，不接入支付。

会员和打卡记录可导出当前筛选范围的全部 CSV，编码为 UTF-8 BOM。程序没有证书签名；目前已在开发机 Windows 上验证，尚未在无开发环境的独立电脑上验证。

开发使用 Python 3.11–3.14，Windows x64 构建使用 Python 3.14。双击 `start.bat` 运行源码，首次安装依赖需要联网。或执行：

```powershell
python -m venv .venv
.venv\Scripts\python -m pip install -r requirements.txt
.venv\Scripts\python run.py
```

`run.py --demo` 使用独立演示数据库。构建执行 `build.bat`，产物位于 `dist/陈程健身/` 和 `dist/ChenChengFitness-1.0.0-windows-x64.zip`。测试执行 `.venv\Scripts\python -m unittest -v`，仅使用临时数据库。GitHub Actions 也提供 Windows 构建。

自行编写的代码和 CC 应用图标采用 MIT 许可证。操作图标来自 Lucide（ISC）；Qt/PySide6 等依赖的许可和来源见 [第三方声明](assets/licenses/THIRD-PARTY.md)。
