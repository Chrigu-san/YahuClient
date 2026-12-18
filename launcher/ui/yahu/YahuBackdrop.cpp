// SPDX-License-Identifier: GPL-3.0-only
/*
 *  Yahu Client
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, version 3.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

#include "YahuBackdrop.h"

#include <QEvent>
#include <QPainter>

#include "YahuStyle.h"

using namespace YahuStyle;

YahuBackdrop::YahuBackdrop(QWidget* parent) : QWidget(parent)
{
    setAttribute(Qt::WA_OpaquePaintEvent, true);
    if (fluid && parent) {
        // the frosted wallpaper must line up with the desktop, so it is drawn again whenever the window moves
        parent->window()->installEventFilter(this);
    }
}

void YahuBackdrop::paintEvent(QPaintEvent*)
{
    QPainter p(this);
    const qreal dpr = devicePixelRatioF();
    const QSize px = size() * dpr;
    if (m_wall.size() != px) {
        // drawn at the screen's real resolution, so the gradients stay smooth and crisp on 4K / high-DPI screens
        m_wall = QPixmap(px);
        m_wall.setDevicePixelRatio(dpr);
        m_wall.fill(fluid ? QColor(Qt::transparent) : ink);
        QPainter w(&m_wall);
        w.setRenderHint(QPainter::Antialiasing, true);
        const QRectF r(rect());

        // black glass: a few very soft lights deep inside the dark, which the translucent panels on top pick up
        const auto glow = [&](QPointF c, qreal radius, QColor color, qreal alpha) {
            QRadialGradient g(c, radius);
            g.setColorAt(0.0, withAlpha(color, alpha));
            g.setColorAt(0.5, withAlpha(color, alpha * 0.35));
            g.setColorAt(1.0, withAlpha(color, 0.0));
            w.fillRect(r, g);
        };
        const qreal k = fluid ? 0.35 : 1.0;
        glow(QPointF(r.width() * 0.82, r.height() * 0.05), r.width() * 0.55, accent, 0.20 * k);
        glow(QPointF(r.width() * 0.12, r.height() * 0.95), r.width() * 0.50, sky, 0.10 * k);
        glow(QPointF(r.width() * 0.55, r.height() * 1.05), r.width() * 0.60, amethyst, 0.12 * k);
        // a whisper of grain-free vignette so the corners fall away
        QRadialGradient vignette(r.center(), qMax(r.width(), r.height()) * 0.75);
        vignette.setColorAt(0.6, withAlpha(Qt::black, 0.0));
        vignette.setColorAt(1.0, withAlpha(Qt::black, fluid ? 0.25 : 0.45));
        w.fillRect(r, vignette);
    }
    if (fluid) {
        paintAurora(p, rect(), this);  // the vivid aurora the glass panes float on
        return;
    }
    p.drawPixmap(0, 0, m_wall);
}

bool YahuBackdrop::eventFilter(QObject* watched, QEvent* event)
{
    if (event->type() == QEvent::Move || event->type() == QEvent::ScreenChangeInternal || event->type() == QEvent::WindowActivate) {
        update();
    }
    return QWidget::eventFilter(watched, event);
}
