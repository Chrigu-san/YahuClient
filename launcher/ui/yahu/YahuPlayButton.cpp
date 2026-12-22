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

#include "YahuPlayButton.h"

#include <QPainter>
#include <QPainterPath>
#include <QtMath>

#include "YahuFxLayer.h"
#include "YahuStyle.h"

namespace {
constexpr qreal kRadius = 18.0;
constexpr qreal kBreathPeriodMs = 2400.0;
constexpr int kGlowPad = 12;  // room around the face for the glow
constexpr qreal kTau = 6.283185307179586;
}  // namespace

YahuPlayButton::YahuPlayButton(QWidget* parent) : QAbstractButton(parent)
{
    setCursor(Qt::PointingHandCursor);
    setFocusPolicy(Qt::TabFocus);
    setAttribute(Qt::WA_Hover, true);

    connect(&m_hoverAnimation, &QVariantAnimation::valueChanged, this, [this](const QVariant& v) {
        m_hover = v.toReal();
        update();
    });
    connect(&m_pressAnimation, &QVariantAnimation::valueChanged, this, [this](const QVariant& v) {
        m_press = v.toReal();
        update();
    });
    connect(&m_shineAnimation, &QVariantAnimation::valueChanged, this, [this](const QVariant& v) {
        m_shine = v.toReal();
        update();
    });
    connect(this, &QAbstractButton::pressed, this, [this] { animateTo(m_pressAnimation, m_press, 1.0, 80); });
    connect(this, &QAbstractButton::released, this, [this] { animateTo(m_pressAnimation, m_press, 0.0, 320); });
    connect(this, &QAbstractButton::clicked, this, [this] { YahuFxLayer::burst(mapToGlobal(rect().center())); });

    m_breathTimer.setInterval(33);
    connect(&m_breathTimer, &QTimer::timeout, this, QOverload<>::of(&QWidget::update));
    m_clock.start();
}

QSize YahuPlayButton::sizeHint() const
{
    // wide enough for the longest label of the current mode, but never narrower than Play
    const QString label = m_mode == Mode::Create ? tr("New instance") : tr("Playing");
    const int content = QFontMetrics(YahuStyle::displayFont(14, QFont::Bold)).horizontalAdvance(label) + 16 + 12;
    return { qMax(176, content + 60) + kGlowPad * 2, 52 + kGlowPad * 2 };
}

void YahuPlayButton::setMode(Mode mode)
{
    if (m_mode == mode) {
        return;
    }
    m_mode = mode;
    updateGeometry();
    updateBreathing();
    update();
}

void YahuPlayButton::animateTo(QVariantAnimation& animation, qreal& current, qreal target, int durationMs)
{
    animation.stop();
    animation.setStartValue(current);
    animation.setEndValue(target);
    animation.setDuration(durationMs);
    animation.setEasingCurve(target > current ? QEasingCurve::OutCubic : QEasingCurve::OutBack);
    animation.start();
}

void YahuPlayButton::enterEvent(QEnterEvent* event)
{
    animateTo(m_hoverAnimation, m_hover, 1.0, 200);
    if (isEnabled()) {
        m_shineAnimation.stop();
        m_shineAnimation.setStartValue(0.0);
        m_shineAnimation.setEndValue(1.0);
        m_shineAnimation.setDuration(650);
        m_shineAnimation.setEasingCurve(QEasingCurve::InOutQuad);
        m_shineAnimation.start();
    }
    QAbstractButton::enterEvent(event);
}

void YahuPlayButton::leaveEvent(QEvent* event)
{
    animateTo(m_hoverAnimation, m_hover, 0.0, 280);
    QAbstractButton::leaveEvent(event);
}

void YahuPlayButton::changeEvent(QEvent* event)
{
    if (event->type() == QEvent::EnabledChange) {
        updateBreathing();
        update();
    }
    QAbstractButton::changeEvent(event);
}

bool YahuPlayButton::event(QEvent* event)
{
    // widgets inside a window are told by these two; ActivationChange only reaches the window itself
    if (event->type() == QEvent::WindowActivate || event->type() == QEvent::WindowDeactivate) {
        updateBreathing();
    }
    return QAbstractButton::event(event);
}

void YahuPlayButton::showEvent(QShowEvent* event)
{
    updateBreathing();
    QAbstractButton::showEvent(event);
}

void YahuPlayButton::hideEvent(QHideEvent* event)
{
    m_breathTimer.stop();
    QAbstractButton::hideEvent(event);
}

void YahuPlayButton::updateBreathing()
{
    // only in the window being used: behind the game it must not take processor time
    if (isVisible() && window()->isActiveWindow() && (isEnabled() || m_mode == Mode::Running)) {
        m_breathTimer.start();
    } else {
        m_breathTimer.stop();
    }
}

void YahuPlayButton::paintEvent(QPaintEvent*)
{
    using namespace YahuStyle;
    QPainter p(this);
    p.setRenderHint(QPainter::Antialiasing, true);

    const bool running = m_mode == Mode::Running;
    const bool active = isEnabled() && !running;
    const qreal now = m_clock.elapsed();
    const qreal breath = 0.5 + 0.5 * qSin(now / kBreathPeriodMs * kTau);

    // it rises a touch under the mouse and gives way when pressed, like a drop of glass
    QRectF face = QRectF(rect()).adjusted(kGlowPad, kGlowPad, -kGlowPad, -kGlowPad);
    face.translate(0, -1.0 * m_hover);
    face.adjust(3.0 * m_press, 2.0 * m_press, -3.0 * m_press, -2.0 * m_press);
    const QPainterPath shape = rounded(face, kRadius);

    // its light falls on the banner below
    if (active) {
        const qreal strength = 0.55 + 0.20 * breath + 0.45 * m_hover;
        p.setPen(Qt::NoPen);
        for (int i = kGlowPad - 1; i >= 1; --i) {
            const qreal fade = 1.0 - qreal(i) / kGlowPad;
            p.setBrush(withAlpha(accent, 0.055 * strength * fade));
            p.drawPath(rounded(face.adjusted(-i, -i + 3, i, i + 1), kRadius + i));
        }
    }

    QColor labelColor;
    if (active) {
        QLinearGradient fill(face.topLeft(), face.bottomRight());
        fill.setColorAt(0.0, mix(accentHi, Qt::white, 0.10 * m_hover));
        fill.setColorAt(0.5, mix(accent, accentHi, 0.45 * m_hover));
        fill.setColorAt(1.0, mix(accentLo, accent, 0.45 * m_hover));
        p.fillPath(shape, fill);
        labelColor = qGray(accent.rgb()) > 150 ? ink : QColor(Qt::white);
    } else {
        p.fillPath(shape, withAlpha(running ? accent : QColor(Qt::white), running ? 0.18 : 0.06));
        labelColor = running ? mix(accentHi, Qt::white, 0.4) : faint;
    }

    p.save();
    p.setClipPath(shape);
    if (active) {
        // light gathers in the upper half, as in a thick lens, and a little comes back at the bottom
        QLinearGradient lens(face.topLeft(), QPointF(face.left(), face.center().y() + 4));
        lens.setColorAt(0.0, withAlpha(Qt::white, 0.24));
        lens.setColorAt(1.0, withAlpha(Qt::white, 0.0));
        p.fillRect(face, lens);
        QRadialGradient pool(QPointF(face.center().x(), face.bottom() + 6), face.width() * 0.5);
        pool.setColorAt(0.0, withAlpha(Qt::white, 0.16 + 0.08 * m_hover));
        pool.setColorAt(1.0, withAlpha(Qt::white, 0.0));
        p.fillRect(face, pool);
        // the glint that runs across when the mouse arrives
        if (m_shine < 1.0) {
            const qreal x = face.left() - 90 + (face.width() + 180) * m_shine;
            QLinearGradient glint(QPointF(x - 42, face.top()), QPointF(x + 42, face.top() + 26));
            glint.setColorAt(0.0, withAlpha(Qt::white, 0.0));
            glint.setColorAt(0.5, withAlpha(Qt::white, 0.34));
            glint.setColorAt(1.0, withAlpha(Qt::white, 0.0));
            p.fillRect(face, glint);
        }
    }
    p.restore();

    QLinearGradient rim(face.topLeft(), face.bottomLeft());
    rim.setColorAt(0.0, withAlpha(Qt::white, active ? 0.38 : 0.12));
    rim.setColorAt(1.0, withAlpha(Qt::white, active ? 0.10 : 0.05));
    p.setPen(QPen(QBrush(rim), 1.0));
    p.setBrush(Qt::NoBrush);
    p.drawPath(rounded(face.adjusted(0.5, 0.5, -0.5, -0.5), kRadius));

    // glyph and label
    const QFont font = displayFont(14, QFont::Bold);
    p.setFont(font);
    const QString label = running ? tr("Playing") : (m_mode == Mode::Create ? tr("New instance") : tr("Play"));
    const QFontMetricsF fm(font);
    const qreal glyph = 16.0;
    const qreal gap = 11.0;
    const qreal startX = face.center().x() - (glyph + gap + fm.horizontalAdvance(label)) / 2.0;
    const qreal cy = face.center().y();

    if (running) {
        // three bars dancing while the game runs
        p.setPen(Qt::NoPen);
        p.setBrush(labelColor);
        for (int i = 0; i < 3; ++i) {
            const qreal h = 6 + 9 * (0.5 + 0.5 * qSin(now / 180.0 + i * 1.7));
            p.drawRoundedRect(QRectF(startX + i * 5.5, cy - h / 2, 3.2, h), 1.6, 1.6);
        }
    } else if (m_mode == Mode::Create) {
        // a plus that turns a quarter under the mouse
        p.save();
        p.translate(startX + glyph / 2, cy);
        p.rotate(m_hover * 90.0);
        p.setPen(QPen(labelColor, 2.6, Qt::SolidLine, Qt::RoundCap));
        p.drawLine(QPointF(-6, 0), QPointF(6, 0));
        p.drawLine(QPointF(0, -6), QPointF(0, 6));
        p.restore();
    } else {
        p.setPen(QPen(labelColor, 3.0, Qt::SolidLine, Qt::RoundCap, Qt::RoundJoin));
        p.setBrush(labelColor);
        const qreal x = startX + 3 + m_hover * 2;
        p.drawPolygon(QPolygonF({ QPointF(x, cy - 6), QPointF(x + 10, cy), QPointF(x, cy + 6) }));
    }

    p.setPen(labelColor);
    p.drawText(QRectF(startX + glyph + gap, face.top(), fm.horizontalAdvance(label) + 4, face.height()), Qt::AlignVCenter | Qt::AlignLeft, label);

    if (hasFocus()) {
        p.setPen(QPen(withAlpha(Qt::white, 0.55), 1.4));
        p.setBrush(Qt::NoBrush);
        p.drawPath(rounded(face.adjusted(-3.5, -3.5, 3.5, 3.5), kRadius + 3.5));
    }
}
