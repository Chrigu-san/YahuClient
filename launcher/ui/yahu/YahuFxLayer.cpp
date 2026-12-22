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

#include "YahuFxLayer.h"

#include <QAbstractItemView>
#include <QApplication>
#include <QDate>
#include <QMouseEvent>
#include <QPainter>
#include <QPainterPath>
#include <QPointer>
#include <QRandomGenerator>
#include <QRegion>
#include <QStyleHints>
#include <QtMath>

#include <cmath>

#include "Application.h"
#include "BaseInstance.h"
#include "InstanceList.h"
#include "YahuStyle.h"
#include "settings/SettingsObject.h"

#ifdef Q_OS_WIN
#include <windows.h>

#include <dwmapi.h>
#pragma comment(lib, "dwmapi.lib")
#endif

using namespace YahuStyle;

namespace {
QPointer<YahuFxLayer> s_layer;

constexpr int kFlakes = 42;
constexpr int kDrift = 16;  // how high the snow lies along the bottom of the window

bool isWinter()
{
    const QString mode = APPLICATION->settings()->get("YahuWinter").toString();
    const int month = QDate::currentDate().month();
    return mode == "on" || (mode != "off" && (month == 12 || month <= 2));
}

bool gameRunning()
{
    auto* instances = APPLICATION->instances();
    for (int i = 0; instances && i < instances->count(); ++i) {
        if (instances->at(i)->isRunning()) {
            return true;
        }
    }
    return false;
}

QRect flakeRect(const QPointF& at, qreal radius)
{
    return QRectF(at.x() - radius - 1, at.y() - radius - 1, radius * 2 + 2, radius * 2 + 2).toAlignedRect();
}
}  // namespace

YahuFxLayer::YahuFxLayer(QWidget* window) : QWidget(window)
{
    setAttribute(Qt::WA_TransparentForMouseEvents, true);
    setAttribute(Qt::WA_NoSystemBackground, true);
    setFocusPolicy(Qt::NoFocus);
    setGeometry(window->rect());
    window->installEventFilter(this);
    qApp->installEventFilter(this);
    m_timer.setInterval(16);
    m_timer.setTimerType(Qt::PreciseTimer);
    connect(&m_timer, &QTimer::timeout, this, &YahuFxLayer::tick);
    s_layer = this;
    m_snowTimer.setInterval(40);
    connect(&m_snowTimer, &QTimer::timeout, this, &YahuFxLayer::fall);
    updateSnow();

    YahuStyle::applyFont();
    connect(QGuiApplication::styleHints(), &QStyleHints::colorSchemeChanged, this, [] { YahuStyle::applyFont(); }, Qt::QueuedConnection);
}

void YahuFxLayer::burst(const QPoint& globalPos)
{
    if (s_layer) {
        s_layer->spawnRing(s_layer->mapFromGlobal(globalPos), 40.0);
    }
}

void YahuFxLayer::refreshWinter()
{
    if (s_layer) {
        s_layer->updateSnow();
    }
}

void YahuFxLayer::updateSnow()
{
    const bool winter = isWinter();
    if (winter != m_winter) {
        m_winter = winter;
        m_flakes.clear();
        update();
    }
    const bool falls = m_winter && window()->isActiveWindow() && !window()->isMinimized();
    if (!falls) {
        m_snowTimer.stop();
        return;
    }
    if (m_flakes.isEmpty()) {
        auto* random = QRandomGenerator::global();
        for (int i = 0; i < kFlakes; ++i) {
            // far ones are small, slow and faint, near ones bigger and quicker
            const qreal depth = std::pow(random->generateDouble(), 2.0);
            m_flakes.append({ QPointF(random->generateDouble() * width(), random->generateDouble() * height()), 0.9 + depth * 1.9,
                              16.0 + depth * 34.0, random->generateDouble() * 6.283, 0.22 + depth * 0.38 });
        }
    }
    raise();
    if (!m_snowTimer.isActive()) {
        m_snowFrame.start();
        m_snowTimer.start();
    }
}

void YahuFxLayer::fall()
{
    // while a game runs the snow rests; once a second it looks whether the game is over
    const int interval = gameRunning() ? 1000 : 40;
    if (m_snowTimer.interval() != interval) {
        m_snowTimer.setInterval(interval);
    }
    if (interval == 1000) {
        return;
    }
    const qreal seconds = qMin<qreal>(m_snowFrame.restart(), 100.0) / 1000.0;
    QRegion dirty;
    for (auto& f : m_flakes) {
        dirty += flakeRect(f.at, f.radius);
        f.phase += seconds * 0.9;
        f.at += QPointF(qSin(f.phase) * 9.0, f.speed) * seconds;
        if (f.at.y() > height() - kDrift / 2.0) {
            f.at = QPointF(QRandomGenerator::global()->generateDouble() * width(), -4.0);
        }
        dirty += flakeRect(f.at, f.radius);
    }
    update(dirty);
}

void YahuFxLayer::spawnRing(const QPointF& at, qreal size)
{
    m_rings.append({ at, 0.0, size });
    raise();
    if (!m_timer.isActive()) {
        m_frame.start();
        m_timer.start();
    }
}

bool YahuFxLayer::eventFilter(QObject* watched, QEvent* event)
{
    if (watched == parent() && event->type() == QEvent::Resize) {
        setGeometry(parentWidget()->rect());
        return false;
    }
    if (watched == parent() && (event->type() == QEvent::ActivationChange || event->type() == QEvent::WindowStateChange)) {
        updateSnow();
    }
    auto* w = qobject_cast<QWidget*>(watched);
    if (event->type() == QEvent::Polish) {
        if (auto* view = qobject_cast<QAbstractItemView*>(watched)) {
            // a list asked for its size before the style sheet reached it keeps rows that are too low, so it measures them again
            QMetaObject::invokeMethod(view, &QAbstractItemView::doItemsLayout, Qt::QueuedConnection);
        }
    }
#ifdef Q_OS_WIN
    if (w && event->type() == QEvent::Show && w->isWindow() && w->windowType() == Qt::Popup) {
        // menus and drop-down lists: Windows 11 cuts the window itself round (8 px, as in the style sheet); older ones ignore it
        const DWORD round = 2;  // DWMWCP_ROUND
        DwmSetWindowAttribute(reinterpret_cast<HWND>(w->winId()), 33 /* DWMWA_WINDOW_CORNER_PREFERENCE */, &round, sizeof(round));
    }
#endif
    if (!w || w->window() != window()) {
        return false;
    }
    if (event->type() == QEvent::MouseButtonPress) {
        auto* me = static_cast<QMouseEvent*>(event);
        // one burst per click, not one per widget in the propagation chain
        if (me->spontaneous() && w == QApplication::widgetAt(me->globalPosition().toPoint())) {
            spawnRing(mapFromGlobal(me->globalPosition()), 14.0);
        }
    }
    return false;
}

bool YahuFxLayer::nativeEvent(const QByteArray& eventType, void* message, qintptr* result)
{
#ifdef Q_OS_WIN
    // WA_TransparentForMouseEvents only works while the layer has no window of its own; if it gets one, tell
    // Windows to send the mouse to whatever lies underneath
    if (eventType == "windows_generic_MSG" && static_cast<MSG*>(message)->message == WM_NCHITTEST) {
        *result = HTTRANSPARENT;
        return true;
    }
#endif
    return QWidget::nativeEvent(eventType, message, result);
}

void YahuFxLayer::tick()
{
    const qreal step = qMin<qreal>(m_frame.restart(), 40.0) / 16.0;
    for (auto& r : m_rings) {
        r.t += 0.075 * step;  // about a quarter of a second
    }
    m_rings.erase(std::remove_if(m_rings.begin(), m_rings.end(), [](const Ring& r) { return r.t >= 1.0; }), m_rings.end());

    const QRect dirty = dirtyRect();
    update(dirty.united(m_lastDirty));
    m_lastDirty = dirty;
    if (m_rings.isEmpty()) {
        m_timer.stop();
    }
}

QRect YahuFxLayer::dirtyRect() const
{
    QRectF bounds;
    for (const auto& r : m_rings) {
        const qreal radius = r.maxRadius * r.t + 4;
        bounds |= QRectF(r.center - QPointF(radius, radius), QSizeF(radius * 2, radius * 2));
    }
    return bounds.toAlignedRect();
}

void YahuFxLayer::paintEvent(QPaintEvent* event)
{
    QPainter p(this);
    p.setRenderHint(QPainter::Antialiasing, true);
    if (m_winter) {
        p.setPen(Qt::NoPen);
        for (const auto& f : m_flakes) {
            if (event->region().intersects(flakeRect(f.at, f.radius))) {
                p.setBrush(withAlpha(Qt::white, f.alpha));
                p.drawEllipse(f.at, f.radius, f.radius);
            }
        }
        if (event->rect().bottom() >= height() - kDrift) {
            // snow lying along the bottom: a few long, uneven waves, cold blue at the foot
            QPainterPath drift(QPointF(0, height()));
            for (int x = 0; x <= width() + 12; x += 12) {
                const qreal wave = qSin(x * 0.011) * 0.5 + qSin(x * 0.027 + 1.7) * 0.3 + qSin(x * 0.071 + 0.6) * 0.2;
                drift.lineTo(x, height() - kDrift * (0.55 + 0.4 * wave));
            }
            drift.lineTo(width(), height());
            QLinearGradient snow(0, height() - kDrift, 0, height());
            snow.setColorAt(0.0, QColor(244, 248, 255, 225));
            snow.setColorAt(1.0, QColor(150, 172, 214, 205));
            p.fillPath(drift, snow);
        }
    }
    p.setBrush(Qt::NoBrush);
    for (const auto& r : m_rings) {
        // a ripple in glass: a thin ring that opens up and fades
        const qreal ease = 1.0 - qPow(1.0 - r.t, 3);
        const qreal radius = 3 + (r.maxRadius - 3) * ease;
        p.setPen(QPen(withAlpha(mix(accentHi, Qt::white, 0.5), (1.0 - r.t) * 0.6), 1.0 + 1.2 * (1.0 - r.t)));
        p.drawEllipse(r.center, radius, radius);
    }
}
