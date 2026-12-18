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
#include "YahuTitleBar.h"

#include <QEvent>
#include <QIcon>
#include <QMouseEvent>
#include <QPainter>
#include <QWindow>

#include "YahuStyle.h"

using namespace YahuStyle;

namespace {
constexpr int kButtonWidth = 48;
}

YahuTitleBar::YahuTitleBar(QWidget* window, QWidget* parent) : QWidget(parent ? parent : window), m_window(window)
{
    setFixedHeight(kHeight);
    setMouseTracking(true);
    // the maximize glyph follows the window state
    window->installEventFilter(this);
}

bool YahuTitleBar::eventFilter(QObject* watched, QEvent* event)
{
    if (watched == m_window && (event->type() == QEvent::WindowStateChange || event->type() == QEvent::WindowTitleChange ||
                                event->type() == QEvent::ActivationChange || event->type() == QEvent::Move)) {
        update();
    }
    return QWidget::eventFilter(watched, event);
}

QRect YahuTitleBar::buttonRect(Button b) const
{
    // just minimize and close, on the right: a launcher has no use for a maximized window
    if (b == Maximize) {
        return {};
    }
    if (fluid) {
        const int size = 30, gap = 6, top = (height() - size) / 2;
        return QRect(width() - 10 - size - (b == Minimize ? size + gap : 0), top, size, size);
    }
    // from the right edge: close, minimize
    const int fromRight = b == Close ? 1 : 2;
    return QRect(width() - fromRight * kButtonWidth, 0, kButtonWidth, height());
}

YahuTitleBar::Button YahuTitleBar::buttonAt(const QPoint& pos) const
{
    for (int i = 0; i < ButtonCount; ++i) {
        if (buttonRect(Button(i)).contains(pos)) {
            return Button(i);
        }
    }
    return None;
}

void YahuTitleBar::mouseMoveEvent(QMouseEvent* event)
{
    const Button b = buttonAt(event->position().toPoint());
    if (b != m_hover) {
        m_hover = b;
        update();
    }
}

void YahuTitleBar::leaveEvent(QEvent*)
{
    m_hover = None;
    m_down = None;
    update();
}

void YahuTitleBar::mousePressEvent(QMouseEvent* event)
{
    if (event->button() == Qt::LeftButton) {
        m_down = buttonAt(event->position().toPoint());
        update();
        if (m_down == None && m_window->windowHandle() && !m_window->isMaximized()) {
            // drag the window by its bar (also from a page laid over it, where the native caption doesn't apply)
            m_window->windowHandle()->startSystemMove();
        }
    }
}

void YahuTitleBar::mouseDoubleClickEvent(QMouseEvent* event)
{
    QWidget::mouseDoubleClickEvent(event);  // no maximize on double click either
}

void YahuTitleBar::mouseReleaseEvent(QMouseEvent* event)
{
    const Button released = buttonAt(event->position().toPoint());
    const Button pressed = m_down;
    m_down = None;
    update();
    if (event->button() != Qt::LeftButton || released == None || released != pressed) {
        return;
    }
    switch (released) {
        case Minimize:
            m_window->showMinimized();
            break;
        case Maximize:
            if (m_window->isMaximized()) {
                m_window->showNormal();
            } else {
                m_window->showMaximized();
            }
            break;
        case Close:
            m_window->close();
            break;
        default:
            break;
    }
}

void YahuTitleBar::paintEvent(QPaintEvent* event)
{
    if (fluid) {
        paintFluid();
        return;
    }
    paintBlack(event);
}

void YahuTitleBar::paintFluid()
{
    QPainter p(this);
    p.setRenderHint(QPainter::Antialiasing, true);
    paintAurora(p, rect(), this);

    const bool active = m_window->isActiveWindow() || window()->isActiveWindow();

    // logo and name on the left
    QIcon(QStringLiteral(":/yahu/logo.svg")).paint(&p, QRect(14, (height() - 20) / 2, 20, 20));
    QFont f = font();
    f.setWeight(QFont::DemiBold);
    p.setFont(f);
    p.setPen(withAlpha(text, active ? 0.9 : 0.5));
    p.drawText(QRect(42, 0, 200, height()), Qt::AlignVCenter | Qt::AlignLeft, QStringLiteral("Yahu Client"));

    // minimize and close: small glass buttons that light up under the mouse (close in a soft red)
    for (const Button b : { Minimize, Close }) {
        const QRectF r = QRectF(buttonRect(b)).adjusted(0.5, 0.5, -0.5, -0.5);
        const bool hot = m_hover == b, down = m_down == b;
        p.setPen(Qt::NoPen);
        if (hot && b == Close) {
            QLinearGradient red(r.topLeft(), r.bottomLeft());
            red.setColorAt(0.0, QColor(0xF8, 0x71, 0x71, down ? 200 : 235));
            red.setColorAt(1.0, QColor(0xDC, 0x26, 0x26, down ? 200 : 235));
            p.setBrush(red);
        } else {
            QLinearGradient glass(r.topLeft(), r.bottomLeft());
            glass.setColorAt(0.0, withAlpha(Qt::white, hot ? (down ? 0.12 : 0.20) : 0.08));
            glass.setColorAt(1.0, withAlpha(Qt::white, hot ? 0.08 : 0.03));
            p.setBrush(glass);
        }
        p.drawRoundedRect(r, 10, 10);
        QLinearGradient rim(r.topLeft(), r.bottomLeft());
        rim.setColorAt(0.0, withAlpha(Qt::white, hot ? 0.22 : 0.10));
        rim.setColorAt(1.0, withAlpha(Qt::white, 0.05));
        p.setPen(QPen(QBrush(rim), 1.0));
        p.setBrush(Qt::NoBrush);
        p.drawRoundedRect(r, 10, 10);

        const QPointF c = r.center();
        p.setPen(QPen(hot ? QColor(Qt::white) : withAlpha(text, active ? 0.8 : 0.45), 1.5, Qt::SolidLine, Qt::RoundCap));
        if (b == Close) {
            p.drawLine(c + QPointF(-4.5, -4.5), c + QPointF(4.5, 4.5));
            p.drawLine(c + QPointF(4.5, -4.5), c + QPointF(-4.5, 4.5));
        } else {
            p.drawLine(c + QPointF(-5, 0), c + QPointF(5, 0));
        }
    }
}

void YahuTitleBar::paintBlack(QPaintEvent*)
{
    QPainter p(this);
    p.setRenderHint(QPainter::Antialiasing, true);

    // a pane of black glass over the backdrop, with a hairline below
    if (fluid) {
        // the bar is the same glass as the window, a touch darker, with a fine light edge below
        paintGlass(p, rect(), this, 0.55);
        p.fillRect(QRectF(0, height() - 1, width(), 1), withAlpha(Qt::white, 0.09));
    } else {
        p.fillRect(rect(), withAlpha(Qt::black, 0.42));
        p.fillRect(QRectF(0, height() - 1, width(), 1), withAlpha(Qt::white, 0.06));
    }

    QIcon(QStringLiteral(":/yahu/logo.svg")).paint(&p, QRect(14, (height() - 20) / 2, 20, 20));
    QFont f = font();
    f.setPointSizeF(f.pointSizeF() - 0.5);
    f.setWeight(QFont::DemiBold);
    p.setFont(f);
    p.setPen(m_window->isActiveWindow() ? withAlpha(text, 0.9) : faint);
    p.drawText(QRect(44, 0, width() - 44 - kButtonWidth * ButtonCount, height()), Qt::AlignVCenter | Qt::AlignLeft, QStringLiteral("Yahu Client"));

    for (int i = 0; i < ButtonCount; ++i) {
        const Button b = Button(i);
        const QRect r = buttonRect(b);
        if (r.isEmpty()) {
            continue;
        }
        const bool hot = m_hover == b;
        if (hot) {
            // rounded pills, like the window controls on a Mac, instead of hard blocks
            const QColor fill = b == Close ? QColor(0xE8, 0x3A, 0x4A, m_down == b ? 255 : 230) : withAlpha(Qt::white, m_down == b ? 0.18 : 0.11);
            p.setPen(Qt::NoPen);
            p.setBrush(fill);
            p.drawRoundedRect(QRectF(r).adjusted(5, 6, -5, -6), 8, 8);
        }
        p.setPen(QPen(hot && b == Close ? QColor(Qt::white) : withAlpha(text, hot ? 1.0 : 0.72), 1.2, Qt::SolidLine, Qt::RoundCap, Qt::RoundJoin));
        p.setBrush(Qt::NoBrush);
        const QPointF c = QRectF(r).center();
        switch (b) {
            case Minimize:
                p.drawLine(QPointF(c.x() - 5, c.y() + 0.5), QPointF(c.x() + 5, c.y() + 0.5));
                break;
            case Maximize:
                if (m_window->isMaximized()) {
                    p.drawRoundedRect(QRectF(c.x() - 5, c.y() - 2, 7, 7), 1.5, 1.5);
                    p.drawLine(QPointF(c.x() - 2, c.y() - 4.5), QPointF(c.x() + 4, c.y() - 4.5));
                    p.drawLine(QPointF(c.x() + 4, c.y() - 4.5), QPointF(c.x() + 4, c.y() + 2));
                } else {
                    p.drawRoundedRect(QRectF(c.x() - 5, c.y() - 5, 10, 10), 2, 2);
                }
                break;
            case Close:
                p.drawLine(QPointF(c.x() - 5, c.y() - 5), QPointF(c.x() + 5, c.y() + 5));
                p.drawLine(QPointF(c.x() + 5, c.y() - 5), QPointF(c.x() - 5, c.y() + 5));
                break;
            default:
                break;
        }
    }
}
