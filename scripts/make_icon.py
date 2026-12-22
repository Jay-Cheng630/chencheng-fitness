from pathlib import Path
from PySide6.QtSvg import QSvgRenderer
from PySide6.QtGui import QImage,QPainter
from PySide6.QtCore import Qt
from PIL import Image
root=Path(__file__).resolve().parents[1]
image=QImage(256,256,QImage.Format.Format_ARGB32); image.fill(Qt.GlobalColor.transparent)
painter=QPainter(image); QSvgRenderer(str(root/'assets/app.svg')).render(painter); painter.end()
image.save(str(root/'assets/app.png'))
Image.open(root/'assets/app.png').save(root/'assets/app.ico',sizes=[(n,n) for n in (16,24,32,48,64,128,256)])
