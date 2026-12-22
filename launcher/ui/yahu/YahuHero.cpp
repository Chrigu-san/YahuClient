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

#include "YahuHero.h"

#include <QAction>
#include <QApplication>
#include <QHBoxLayout>
#include <QMenu>
#include <QMouseEvent>
#include <QPainter>
#include <QPainterPath>
#include <QToolButton>
#include <QVBoxLayout>
#include <QtMath>

#include <algorithm>
#include <array>

#include "Application.h"
#include "BaseInstance.h"
#include "InstanceList.h"
#include "LaunchProgress.h"
#include "MMCTime.h"
#include "YahuInstanceInfo.h"
#include "YahuPlayButton.h"
#include "YahuStyle.h"
#include "icons/IconList.h"
#include "minecraft/auth/AccountList.h"

using namespace YahuStyle;

namespace {
constexpr int kHeight = 292;
constexpr int kMarginX = 28;      // banner inset from the hero's edges
constexpr int kMarginTop = 12;
constexpr int kMarginBottom = 8;
constexpr int kInnerPad = 32;     // text inset inside the banner
constexpr qreal kOrbit = 84.0;    // half the width kept free for the floating instance on the right
constexpr qreal kItem = 96.0;     // edge length of the floating instance icon
constexpr qreal kTau = 6.283185307179586;

// Cheap deterministic noise so the landscape looks the same every frame.
qreal hash(int n)
{
    n = (n << 13) ^ n;
    return 1.0 - ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / 1073741824.0;
}
}  // namespace

YahuHero::YahuHero(QAction* launchAction,
                   QAction* killAction,
                   QAction* editAction,
                   QAction* folderAction,
                   QAction* updateAction,
                   const QList<QAction*>& moreActions,
                   QWidget* parent)
    : QWidget(parent), m_launchAction(launchAction), m_killAction(killAction), m_editAction(editAction), m_folderAction(folderAction), m_updateAction(updateAction)
{
    setObjectName(QStringLiteral("yahuHero"));
    setFixedHeight(kHeight);
    setAttribute(Qt::WA_TranslucentBackground, true);
    setMouseTracking(true);

    m_play = new YahuPlayButton(this);
    connect(m_play, &QAbstractButton::clicked, this, [this] {
        if (!m_instance && m_libraryEmpty && m_createAction) {
            m_createAction->trigger();
        } else {
            m_launchAction->trigger();
        }
    });

    m_launchMenuButton = makeGhostButton(QString(), QString());
    m_launchMenuButton->setIcon(QIcon(QStringLiteral(":/yahu/chevron-down.svg")));
    m_launchMenuButton->setIconSize(QSize(16, 16));
    m_launchMenuButton->setToolButtonStyle(Qt::ToolButtonIconOnly);
    m_launchMenuButton->setToolTip(tr("More ways to launch"));
    m_launchMenuButton->setFixedWidth(46);
    connect(m_launchMenuButton, &QToolButton::clicked, this, [this] {
        // the launch menu is rebuilt whenever the selection changes, so look it up at click time
        if (auto* menu = m_launchAction->menu()) {
            menu->popup(m_launchMenuButton->mapToGlobal(QPoint(0, m_launchMenuButton->height() + 6)));
        }
    });

    m_stopButton = makeGhostButton(tr("Stop"), QStringLiteral("kill"));
    m_stopButton->setObjectName(QStringLiteral("yahuStop"));
    connect(m_stopButton, &QToolButton::clicked, m_killAction, &QAction::trigger);
    m_updateButton = makeGhostButton(tr("Update"), QStringLiteral("checkupdate"));
    m_updateButton->setToolTip(tr("Bring all mods, or the whole instance, to a newer version"));
    connect(m_updateButton, &QToolButton::clicked, m_updateAction, &QAction::trigger);
    m_editButton = makeGhostButton(QString(), QStringLiteral("instance-settings"));
    m_editButton->setToolTip(tr("Edit instance"));
    m_editButton->setFixedWidth(46);
    connect(m_editButton, &QToolButton::clicked, m_editAction, &QAction::trigger);
    m_folderButton = makeGhostButton(QString(), QStringLiteral("viewfolder"));
    m_folderButton->setToolTip(tr("Open instance folder"));
    m_folderButton->setFixedWidth(46);
    connect(m_folderButton, &QToolButton::clicked, m_folderAction, &QAction::trigger);

    m_moreMenu = new QMenu(this);
    m_moreMenu->addActions(moreActions);
    m_moreButton = makeGhostButton(QString(), QString());
    m_moreButton->setText(QStringLiteral("•••"));
    m_moreButton->setToolTip(tr("More actions"));
    m_moreButton->setFixedWidth(46);
    connect(m_moreButton, &QToolButton::clicked, this,
            [this] { m_moreMenu->popup(m_moreButton->mapToGlobal(QPoint(0, m_moreButton->height() + 6))); });

    auto* buttons = new QHBoxLayout;
    buttons->setContentsMargins(0, 0, 0, 0);
    buttons->setSpacing(8);
    buttons->addWidget(m_play);
    buttons->addWidget(m_launchMenuButton);
    buttons->addSpacing(4);
    buttons->addWidget(m_stopButton);
    buttons->addWidget(m_updateButton);
    buttons->addWidget(m_editButton);
    buttons->addWidget(m_folderButton);
    buttons->addWidget(m_moreButton);
    buttons->addStretch(1);

    auto* layout = new QVBoxLayout(this);
    // the text block is painted; the buttons sit underneath it, inside the banner (the play button has a 12px glow pad)
    layout->setContentsMargins(kMarginX + kInnerPad - 12, 0, kMarginX + kInnerPad, kMarginBottom + 18);
    layout->addStretch(1);
    layout->addLayout(buttons);

    setStyleSheet(QStringLiteral(R"QSS(
        QToolButton[yahuGhost="true"] {
            background: %1; color: %2; border: 1px solid %3;
            border-radius: 16px; padding: 0px 13px; min-height: 48px; font-weight: 600;
        }
        QToolButton[yahuGhost="true"]:hover { border-color: %4; background: %5; }
        QToolButton[yahuGhost="true"]:pressed { background: %3; }
        QToolButton[yahuGhost="true"]:disabled { color: %6; }
        QToolButton#yahuStop { color: %7; border-color: %7; }
    )QSS")
                      // with Fluid Glass the small buttons are clear glass too
                      .arg(fluid ? QStringLiteral("rgba(255,255,255,0.07)") : withAlpha(ink, 0.72).name(QColor::HexArgb), text.name(),
                           withAlpha(text, fluid ? 0.10 : 0.14).name(QColor::HexArgb),
                           withAlpha(text, fluid ? 0.22 : 0.35).name(QColor::HexArgb),
                           fluid ? QStringLiteral("rgba(255,255,255,0.13)") : withAlpha(raisedHi, 0.9).name(QColor::HexArgb), faint.name(),
                           danger.name()));

    for (auto* action : { m_launchAction, m_killAction, m_editAction, m_folderAction, m_updateAction }) {
        connect(action, &QAction::changed, this, &YahuHero::syncActions);
    }

    connect(&m_swapAnimation, &QVariantAnimation::valueChanged, this, [this](const QVariant& v) {
        m_swap = v.toReal();
        m_spin = m_swap * 140.0;  // the comet sprints ahead while the new selection slides in
        update();
    });

    m_frameTimer.setInterval(16);
    m_frameTimer.setTimerType(Qt::PreciseTimer);
    connect(&m_frameTimer, &QTimer::timeout, this, [this] {
        m_look += (m_lookTarget - m_look) * 0.06;
        update(bannerRect().toAlignedRect());
    });
    m_clock.start();
    qApp->installEventFilter(this);

    // the start of the selected instance shows here, no progress window
    connect(LaunchProgress::instance(), &LaunchProgress::changed, this, [this](const QString& id) {
        if (m_instance && m_instance->id() == id) {
            update();
        }
    });

    setInstance(nullptr);
}

QToolButton* YahuHero::makeGhostButton(const QString& label, const QString& iconName)
{
    auto* button = new QToolButton(this);
    button->setProperty("yahuGhost", true);
    button->setText(label);
    if (!iconName.isEmpty()) {
        button->setIcon(QIcon::fromTheme(iconName));
        button->setIconSize(QSize(20, 20));
    }
    button->setCursor(Qt::PointingHandCursor);
    button->setToolButtonStyle(label.isEmpty() ? Qt::ToolButtonIconOnly : Qt::ToolButtonTextBesideIcon);
    return button;
}

QRectF YahuHero::bannerRect() const
{
    return QRectF(rect()).adjusted(kMarginX, kMarginTop, -kMarginX, -kMarginBottom);
}

void YahuHero::setCreateAction(QAction* createAction)
{
    m_createAction = createAction;
    connect(createAction, &QAction::changed, this, &YahuHero::syncActions);
    refresh();
}

void YahuHero::setInstance(BaseInstance* instance)
{
    const bool changed = instance != m_instance.data();
    m_instance = instance;
    refresh();
    if (changed) {
        m_swapAnimation.stop();
        m_swapAnimation.setStartValue(0.0);
        m_swapAnimation.setEndValue(1.0);
        m_swapAnimation.setDuration(700);
        m_swapAnimation.setEasingCurve(QEasingCurve::OutQuint);
        m_swapAnimation.start();
    }
}

void YahuHero::refresh()
{
    m_libraryEmpty = APPLICATION->instances()->count() == 0;
    m_chips.clear();
    m_eyebrow.clear();
    if (m_instance) {
        m_running = m_instance->isRunning();
        m_title = m_instance->name();
        const auto info = YahuInstanceInfo::of(m_instance);
        if (!info.minecraft.isEmpty()) {
            m_chips << tr("Minecraft %1").arg(info.minecraft);
        }
        if (!info.loader.isEmpty()) {
            m_chips << info.loader << modCount(YahuInstanceInfo::countMods(m_instance));
        }
        const bool times = APPLICATION->settings()->get("ShowGameTime").toBool();
        if (times && m_instance->totalTimePlayed() > 0) {
            m_chips << tr("%1 played").arg(Time::prettifyDuration(m_instance->totalTimePlayed(),
                                                                  APPLICATION->settings()->get("ShowGameTimeWithoutDays").toBool()));
        }
        m_eyebrow = m_running                       ? tr("Playing now")
                    : m_instance->lastLaunch() > 0 ? tr("Jump back in")
                                                   : tr("Ready to play");
        m_meta = m_instance->hasCrashed()       ? tr("Minecraft crashed last time. The log is under Edit instance.")
                 : m_running                    ? tr("Have fun!")
                 : m_instance->lastLaunch() > 0 ? tr("Last played %1").arg(Time::relativeAgo(m_instance->lastLaunch()))
                                                : tr("Never played");
        m_icon = APPLICATION->icons()->getIcon(m_instance->iconKey());
    } else if (m_libraryEmpty) {
        m_running = false;
        m_title = tr("No instances yet");
        m_meta = tr("Create one to start playing. Pick a Minecraft version and you're set.");
        m_icon = QIcon(QStringLiteral(":/yahu/logo.svg"));
    } else {
        m_running = false;
        const auto account = APPLICATION->accounts()->defaultAccount();
        const QString name = account ? account->profileName() : QString();
        m_title = name.isEmpty() ? tr("Welcome back") : tr("Welcome back, %1").arg(name);
        m_meta = tr("Pick an instance below.");
        m_icon = QIcon(QStringLiteral(":/yahu/logo.svg"));
    }
    syncActions();
    update();
}

void YahuHero::syncActions()
{
    const bool creating = !m_instance && m_libraryEmpty && m_createAction;
    if (creating) {
        m_play->setMode(YahuPlayButton::Mode::Create);
        m_play->setEnabled(m_createAction->isEnabled());
        m_play->setToolTip(tr("Create your first instance"));
    } else {
        m_play->setMode(m_running ? YahuPlayButton::Mode::Running : YahuPlayButton::Mode::Play);
        m_play->setEnabled(m_instance && m_launchAction->isEnabled() && !m_running);
        m_play->setToolTip(m_instance ? tr("Launch %1").arg(m_instance->name()) : tr("Select an instance first"));
    }
    // instance tools only make sense once something is selected
    const bool hasInstance = m_instance;
    m_launchMenuButton->setVisible(hasInstance && !m_running);
    m_launchMenuButton->setEnabled(m_launchAction->isEnabled());
    m_stopButton->setVisible(m_running && m_killAction->isEnabled());
    m_editButton->setVisible(hasInstance);
    m_editButton->setEnabled(m_editAction->isEnabled());
    m_updateButton->setVisible(hasInstance && !m_running);
    m_updateButton->setEnabled(m_updateAction->isEnabled());
    m_folderButton->setVisible(hasInstance);
    m_folderButton->setEnabled(m_folderAction->isEnabled());
    m_moreButton->setVisible(hasInstance);
}

void YahuHero::updateRunning()
{
    const bool animate = isVisible() && window()->isActiveWindow() && !window()->isMinimized();
    if (animate && !m_frameTimer.isActive()) {
        m_frameTimer.start();
    } else if (!animate) {
        m_frameTimer.stop();
    }
}

void YahuHero::showEvent(QShowEvent* event)
{
    QWidget::showEvent(event);
    updateRunning();
}

void YahuHero::hideEvent(QHideEvent* event)
{
    QWidget::hideEvent(event);
    m_frameTimer.stop();
}

bool YahuHero::event(QEvent* event)
{
    // widgets inside a window are told by these two; ActivationChange only reaches the window itself
    if (event->type() == QEvent::WindowActivate || event->type() == QEvent::WindowDeactivate) {
        updateRunning();
    }
    return QWidget::event(event);
}

bool YahuHero::eventFilter(QObject* watched, QEvent* event)
{
    if (event->type() == QEvent::MouseMove) {
        auto* w = qobject_cast<QWidget*>(watched);
        if (w && w->window() == window()) {
            // the landscape and the block react to the cursor wherever it is in the window
            const QPointF local = mapFromGlobal(static_cast<QMouseEvent*>(event)->globalPosition());
            const QRectF banner = bannerRect();
            m_lookTarget = QPointF(qBound(-1.0, (local.x() - banner.center().x()) / (banner.width() / 2), 1.0),
                                   qBound(-1.0, (local.y() - banner.center().y()) / 300.0, 1.0));
        }
    }
    return false;
}

void YahuHero::paintEmblem(QPainter& p, const QPointF& center, qreal t)
{
    // kept simple on purpose: the instance icon floats gently over the hills, its soft shadow on the ground
    // shrinks and fades a little as it rises
    const qreal lift = 0.5 + 0.5 * qSin(t * kTau / 4.0);  // 0 low, 1 high
    const qreal size = kItem * (0.82 + 0.18 * m_swap);
    const QPointF item = center + QPointF(0, -10 - lift * 8);

    p.save();
    p.setPen(Qt::NoPen);
    const QPointF ground(center.x(), center.y() + kItem * 0.6);
    p.setBrush(withAlpha(Qt::black, 0.32 - 0.1 * lift));
    p.drawEllipse(ground, size * (0.36 - 0.06 * lift), 6 - 1.5 * lift);
    p.restore();

    // the icon, drawn from a pixmap so the float stays smooth
    const QPixmap pm = squareIcon(m_icon, int(kItem), devicePixelRatioF());
    p.save();
    p.setOpacity(qBound(0.0, m_swap * 1.5, 1.0));
    const QRectF target(item.x() - size / 2, item.y() - size / 2, size, size);
    p.setClipPath(rounded(target, 22), Qt::IntersectClip);
    p.drawPixmap(target, pm, QRectF(pm.rect()));
    p.restore();
}

void YahuHero::paintLandscape(QPainter& p, const QRectF& b, qreal t)
{
    const qreal lx = m_look.x();
    const qreal ly = m_look.y();

    // black glass base
    QLinearGradient base(b.topLeft(), b.bottomRight());
    // with Fluid Glass the banner is a darker pane of the same frosted glass
    const qreal a = fluid ? 0.45 : 1.0;
    base.setColorAt(0.0, withAlpha(mix(ink, accent, 0.10), a));
    base.setColorAt(0.55, withAlpha(mix(ink, Qt::black, 0.35), a));
    base.setColorAt(1.0, withAlpha(mix(ink, amethyst, 0.12), a));
    p.fillRect(b, base);

    // slow drifting lights, following the mouse a little
    const auto orb = [&](qreal fx, qreal fy, qreal radius, QColor color, qreal alpha, qreal phase, qreal parallax) {
        const QPointF c(b.left() + b.width() * fx + qSin(t * 0.35 + phase) * 26 - lx * parallax,
                        b.top() + b.height() * fy + qCos(t * 0.28 + phase) * 16 - ly * parallax * 0.5);
        QRadialGradient g(c, radius);
        g.setColorAt(0.0, withAlpha(color, alpha));
        g.setColorAt(0.45, withAlpha(color, alpha * 0.3));
        g.setColorAt(1.0, withAlpha(color, 0.0));
        p.fillRect(b, g);
    };
    orb(0.78, 0.20, b.width() * 0.42, accent, 0.55, 0.0, 22);
    orb(0.25, 1.00, b.width() * 0.38, sky, 0.28, 2.0, 14);
    orb(0.55, 0.95, b.width() * 0.45, amethyst, 0.30, 4.0, 30);

    // fine stars, smooth and barely moving
    p.setPen(Qt::NoPen);
    for (int i = 0; i < 46; ++i) {
        const qreal x = b.left() + (0.5 + 0.5 * hash(i * 7 + 1)) * b.width() - lx * 6;
        const qreal y = b.top() + (0.5 + 0.5 * hash(i * 13 + 5)) * b.height() - ly * 3;
        const qreal tw = 0.3 + 0.7 * (0.5 + 0.5 * qSin(t * (0.8 + 0.8 * (0.5 + 0.5 * hash(i))) + i));
        const qreal s = hash(i * 3) > 0.75 ? 1.8 : 1.1;
        p.setBrush(withAlpha(text, 0.45 * tw));
        p.drawEllipse(QPointF(x, y), s, s);
    }
}

void YahuHero::paintEvent(QPaintEvent*)
{
    QPainter p(this);
    p.setRenderHint(QPainter::Antialiasing, true);
    p.setRenderHint(QPainter::SmoothPixmapTransform, true);

    const QRectF banner = bannerRect();
    const qreal t = m_clock.elapsed() / 1000.0;
    const QColor tone = m_running ? gold : accent;
    const QPainterPath shape = rounded(banner, kRadiusCard + 4);

    if (fluid) {
        // Liquid Glass: the banner is one big clear pane over the aurora, the instance glowing inside it
        paintLiquidGlass(p, banner, 28, this, 0.12);
        p.save();
        p.setClipPath(rounded(banner, 28));
        const QPointF stage(banner.right() - kInnerPad - kOrbit - 24 + m_look.x() * 6, banner.center().y() - 6 + m_look.y() * 3);
        // calm rings around the emblem, like ripples in glass, with one small light gliding along each
        p.setRenderHint(QPainter::Antialiasing, true);
        for (int k = 0; k < 5; ++k) {
            const qreal r = 62 + k * 34 + 3 * qSin(t * 0.6 - k * 0.7);
            const qreal fade = 1.0 - k / 5.0;
            p.setPen(QPen(withAlpha(Qt::white, 0.055 * fade + 0.01), 1.0));
            p.setBrush(Qt::NoBrush);
            p.drawEllipse(stage, r, r);
            const qreal start = (t * (14 - k * 2) + k * 70) * 16;
            QConicalGradient arc(stage, -start / 16.0);
            arc.setColorAt(0.0, withAlpha(mix(tone, Qt::white, 0.35), 0.55 * fade));
            arc.setColorAt(0.12, withAlpha(tone, 0.0));
            arc.setColorAt(1.0, withAlpha(tone, 0.0));
            p.setPen(QPen(QBrush(arc), 1.4, Qt::SolidLine, Qt::RoundCap));
            p.drawEllipse(stage, r, r);
        }
        // a pane of glass right behind the emblem
        QRadialGradient disc(stage, 74);
        disc.setColorAt(0.0, withAlpha(Qt::white, 0.07));
        disc.setColorAt(1.0, withAlpha(Qt::white, 0.0));
        p.setPen(Qt::NoPen);
        p.setBrush(disc);
        p.drawEllipse(stage, 74, 74);
        paintEmblem(p, stage, t);
        p.restore();
    } else {
    // soft shadow under the banner
    p.setPen(Qt::NoPen);
    for (int i = 4; i >= 1; --i) {
        p.setBrush(withAlpha(Qt::black, 0.10));
        p.drawPath(rounded(banner.adjusted(-i * 2, -i + 6, i * 2, i * 3 + 6), kRadiusCard + 4 + i * 2));
    }

    p.save();
    p.setClipPath(shape);
    paintLandscape(p, banner, t);
    p.setRenderHint(QPainter::Antialiasing, true);

    // the instance emblem on the right, glowing in the instance's tone
    const QPointF stage(banner.right() - kInnerPad - kOrbit - 24 + m_look.x() * 10, banner.center().y() - 6 + m_look.y() * 5);
    {
        QRadialGradient glow(stage, 170);
        glow.setColorAt(0.0, withAlpha(tone, 0.12));
        glow.setColorAt(1.0, withAlpha(tone, 0.0));
        p.fillRect(banner, glow);
        paintEmblem(p, stage, t);
    }

    // legibility veil on the left
    {
        QLinearGradient veil(banner.topLeft(), banner.topRight());
        // lighter over a sunset, the white text still reads on it
        veil.setColorAt(0.0, withAlpha(ink, 0.7));
        veil.setColorAt(0.5, withAlpha(ink, 0.2));
        veil.setColorAt(0.75, withAlpha(ink, 0.0));
        p.fillRect(banner, veil);
    }
    p.restore();

    // block edges: light on top and left, dark at the bottom and right
    blockEdges(p, banner, kRadiusCard + 4, 4.0);
    }

    // text block
    {
        const qreal slide = (1.0 - m_swap) * 24.0;
        const qreal left = banner.left() + kInnerPad;
        const qreal textWidth = banner.width() - kInnerPad * 2 - kOrbit * 2 - 60;
        qreal y = banner.top() + 28;

        p.setOpacity(qBound(0.0, m_swap * 1.6, 1.0));

        if (!m_eyebrow.isEmpty()) {
            QFont small = font();
            small.setWeight(QFont::DemiBold);
            const QFontMetricsF sm(small);
            p.setFont(small);
            p.setPen(m_running ? gold : accentHi);
            p.drawText(QPointF(left + slide * 0.5, y + sm.ascent()), m_eyebrow);
            y += sm.height() + 2;
        } else {
            y += 18;
        }

        QFont title = displayFont(27, QFont::Black);
        title.setLetterSpacing(QFont::PercentageSpacing, 98);
        const QFontMetricsF tm(title);
        p.setFont(title);
        p.setPen(text);
        p.drawText(QPointF(left + slide, y + tm.ascent()), tm.elidedText(m_title, Qt::ElideRight, qMax(80.0, textWidth)));
        y += tm.height() + 8;

        // the facts as small glass chips; those that don't fit are left out
        if (!m_chips.isEmpty()) {
            QFont chipFont = font();
            chipFont.setPointSizeF(chipFont.pointSizeF() - 0.5);
            chipFont.setWeight(QFont::Medium);
            const QFontMetricsF cm(chipFont);
            p.setFont(chipFont);
            qreal x = left + slide * 1.3;
            for (const QString& chip : m_chips) {
                const qreal w = cm.horizontalAdvance(chip) + 22;
                if (x + w > left + qMax(80.0, textWidth) + 40) {
                    break;
                }
                const QRectF r(x, y, w, 26);
                p.setPen(QPen(withAlpha(Qt::white, 0.08), 1.0));
                p.setBrush(withAlpha(Qt::white, 0.07));
                p.drawRoundedRect(r.adjusted(0.5, 0.5, -0.5, -0.5), 13, 13);
                p.setPen(mix(muted, text, 0.55));
                p.drawText(r, Qt::AlignCenter, chip);
                x += w + 7;
            }
            y += 26 + 9;
        }

        const QFont metaFont = font();
        const QFontMetricsF mm(metaFont);
        p.setFont(metaFont);
        p.setPen(m_instance && m_instance->hasCrashed() && !m_running ? danger : muted);
        p.drawText(QPointF(left + slide * 1.5, y + mm.ascent()), mm.elidedText(m_meta, Qt::ElideRight, qMax(80.0, textWidth)));
        p.setOpacity(1.0);
    }

    // the start in progress: one quiet line right under the Play button, and a thin bar along the bottom of the banner
    if (m_instance) {
        const auto state = LaunchProgress::instance()->state(m_instance->id());
        if (state.active) {
            QFont small = font();
            small.setPointSizeF(small.pointSizeF() - 0.5);
            small.setWeight(QFont::DemiBold);
            p.setFont(small);
            p.setPen(withAlpha(text, 0.85));
            const QRect play = m_play->geometry();
            // the Play button has a 12px glow pad around its face
            p.drawText(QPointF(play.left() + 14, play.bottom() - 12 + QFontMetricsF(small).ascent() + 4),
                       LaunchProgress::describe(state));

            // the bar follows the banner's own round corners
            p.save();
            p.setClipPath(rounded(banner, fluid ? 28 : kRadiusCard + 4));
            const QRectF track(banner.left(), banner.bottom() - 4, banner.width(), 4);
            p.fillRect(track, withAlpha(Qt::white, 0.08));
            QRectF done = track;
            if (state.fraction >= 0) {
                done.setWidth(track.width() * qBound(0.0, state.fraction, 1.0));
            } else {
                // nothing to measure yet: a short light runs back and forth
                const qreal w = track.width() * 0.18;
                done = QRectF(track.left() + (track.width() - w) * (0.5 + 0.5 * qSin(m_clock.elapsed() / 1000.0 * 2.6)), track.top(), w, 4);
            }
            QLinearGradient fill(done.topLeft(), done.topRight());
            fill.setColorAt(0.0, accentLo);
            fill.setColorAt(1.0, accentHi);
            p.fillRect(done, fill);
            p.restore();
        }
    }
}
