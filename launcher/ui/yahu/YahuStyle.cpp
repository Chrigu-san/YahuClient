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

#include "YahuStyle.h"

#include <QtMath>

#include <QApplication>
#include <QFontDatabase>
#include <QDateTime>
#include <QFileInfo>
#include <QHash>
#include <QImage>
#include <QPainter>
#include <QScreen>
#include <QWidget>

#ifdef Q_OS_WIN
#include <windows.h>
#endif

#include <cmath>
#include <iterator>

namespace YahuStyle {

void loadFonts()
{
    QFontDatabase::addApplicationFont(":/yahu/fonts/Unbounded.ttf");
    QFontDatabase::addApplicationFont(":/yahu/fonts/Silkscreen-Regular.ttf");
    QFontDatabase::addApplicationFont(":/yahu/fonts/InstrumentSans.ttf");

    applyFont();
}

void applyFont()
{
    if (!QFontDatabase::hasFamily(uiFamily)) {
        return;
    }
    static const qreal size = QApplication::font().pointSizeF() + 0.5;
    QFont font(uiFamily);
    font.setPointSizeF(size);
    font.setHintingPreference(QFont::PreferNoHinting);
    QApplication::setFont(font);
}

QFont displayFont(qreal pointSize, QFont::Weight weight)
{
    QFont font(QFontDatabase::hasFamily(uiFamily) ? uiFamily : QApplication::font().family());
    font.setPointSizeF(pointSize);
    font.setWeight(weight >= QFont::Black ? QFont::ExtraBold : weight);
    font.setHintingPreference(QFont::PreferNoHinting);
    return font;
}

QFont pixelFont(int pixelSize)
{
    // small caps labels: the UI face, semibold and spaced out, smooth like everything else
    QFont font(QFontDatabase::hasFamily(uiFamily) ? uiFamily : QApplication::font().family());
    font.setPixelSize(qMax(10, pixelSize + 2));
    font.setWeight(QFont::DemiBold);
    font.setCapitalization(QFont::AllUppercase);
    font.setLetterSpacing(QFont::AbsoluteSpacing, 0.8);
    font.setHintingPreference(QFont::PreferNoHinting);
    return font;
}

QPainterPath chamfer(const QRectF& r, qreal cut)
{
    cut = qMin(cut, qMin(r.width(), r.height()) / 2.0);
    QPainterPath path;
    path.moveTo(r.left() + cut, r.top());
    path.lineTo(r.right() - cut, r.top());
    path.lineTo(r.right(), r.top() + cut);
    path.lineTo(r.right(), r.bottom() - cut);
    path.lineTo(r.right() - cut, r.bottom());
    path.lineTo(r.left() + cut, r.bottom());
    path.lineTo(r.left(), r.bottom() - cut);
    path.lineTo(r.left(), r.top() + cut);
    path.closeSubpath();
    return path;
}

QPainterPath rounded(const QRectF& r, qreal radius)
{
    QPainterPath path;
    radius = qMin(radius, qMin(r.width(), r.height()) / 2.0);
    if (radius <= 0.5) {
        path.addRect(r);
    } else {
        path.addRoundedRect(r, radius, radius);
    }
    return path;
}

// Glass edges instead of block edges: a fine rim that is bright where light hits (top, a little on the left) and nearly gone
// at the bottom, plus a soft sheen just under the top edge. The same call as before, so every widget gets the new look.
void blockEdges(QPainter& p, const QRectF& r, qreal radius, qreal width, qreal strength)
{
    Q_UNUSED(width);
    p.save();
    p.setRenderHint(QPainter::Antialiasing, true);
    const QRectF rim = r.adjusted(0.5, 0.5, -0.5, -0.5);
    QLinearGradient edge(rim.topLeft(), rim.bottomLeft());
    edge.setColorAt(0.0, withAlpha(Qt::white, 0.30 * strength));
    edge.setColorAt(0.35, withAlpha(Qt::white, 0.10 * strength));
    edge.setColorAt(1.0, withAlpha(Qt::white, 0.05 * strength));
    p.setPen(QPen(QBrush(edge), 1.0));
    p.setBrush(Qt::NoBrush);
    p.drawPath(rounded(rim, radius));
    p.setClipPath(rounded(r, radius));
    QLinearGradient sheen(r.topLeft(), QPointF(r.left(), r.top() + qMin(r.height() * 0.5, 46.0)));
    sheen.setColorAt(0.0, withAlpha(Qt::white, 0.07 * strength));
    sheen.setColorAt(1.0, withAlpha(Qt::white, 0.0));
    p.fillRect(QRectF(r.left(), r.top(), r.width(), qMin(r.height() * 0.5, 46.0)), sheen);
    p.restore();
}

QColor blockColor(int index)
{
    // one accent for the whole launcher, like Lunar: navigation and panels no longer wear a rainbow
    Q_UNUSED(index);
    return accent;
}

QList<Palette> palettes()
{
    return {
        // the default: frosted glass over the desktop (falls back to Black glass where Windows can't blur)
        { QStringLiteral("fluid"), QObject::tr("Fluid Glass"), QColor(0x04, 0x04, 0x06), QColor(0x0B, 0x0B, 0x10), QColor(0x13, 0x13, 0x1B),
          QColor(0x1B, 0x1B, 0x26), QColor(0x1D, 0x1D, 0x28), QColor(0x2E, 0x2E, 0x3E), QColor(0xF5, 0xF5, 0xF9), QColor(0xB4, 0xB5, 0xC6),
          QColor(0x78, 0x79, 0x8C), QColor(0x8B, 0x6C, 0xFF), QColor(0xA8, 0x92, 0xFF), QColor(0x6B, 0x4F, 0xE0) },
        // black glass with a violet light, like the in-game menu
        { QStringLiteral("glass"), QObject::tr("Black"), QColor(0x04, 0x04, 0x06), QColor(0x0B, 0x0B, 0x10), QColor(0x13, 0x13, 0x1B),
          QColor(0x1B, 0x1B, 0x26), QColor(0x1D, 0x1D, 0x28), QColor(0x2E, 0x2E, 0x3E), QColor(0xF5, 0xF5, 0xF9), QColor(0xA9, 0xAA, 0xBC),
          QColor(0x6A, 0x6B, 0x7E), QColor(0x8B, 0x6C, 0xFF), QColor(0xA8, 0x92, 0xFF), QColor(0x6B, 0x4F, 0xE0) },
        // night blue surfaces under bright block colors
        { QStringLiteral("overworld"), QObject::tr("Overworld"), QColor(0x10, 0x13, 0x1F), QColor(0x17, 0x1C, 0x2C),
          QColor(0x1F, 0x26, 0x39), QColor(0x28, 0x31, 0x49), QColor(0x2A, 0x33, 0x50), QColor(0x3A, 0x46, 0x70), QColor(0xF7, 0xF8, 0xFC),
          QColor(0xB4, 0xBC, 0xD6), QColor(0x6E, 0x78, 0x9A), QColor(0x6C, 0xD8, 0x3E), QColor(0x9C, 0xF0, 0x6C), QColor(0x3E, 0x9A, 0x22) },
        { QStringLiteral("black"), QObject::tr("Graphite"), QColor(0x03, 0x03, 0x04), QColor(0x09, 0x09, 0x0B), QColor(0x10, 0x10, 0x13),
          QColor(0x17, 0x17, 0x1B), QColor(0x1A, 0x1A, 0x1F), QColor(0x2A, 0x2A, 0x31), QColor(0xF4, 0xF5, 0xF2), QColor(0x9E, 0xA0, 0xA6),
          QColor(0x5C, 0x5E, 0x66), QColor(0x5B, 0xE3, 0x6B), QColor(0x86, 0xF2, 0x93), QColor(0x2F, 0x9C, 0x3E) },
        // the first Yahu look: dark moss instead of graphite
        { QStringLiteral("night-grass"), QObject::tr("Night Grass"), QColor(0x0A, 0x0F, 0x0B), QColor(0x12, 0x1A, 0x14),
          QColor(0x18, 0x23, 0x1A), QColor(0x20, 0x2E, 0x23), QColor(0x24, 0x33, 0x29), QColor(0x34, 0x48, 0x3A), QColor(0xEC, 0xF3, 0xEA),
          QColor(0x9D, 0xB0, 0xA2), QColor(0x5F, 0x72, 0x66), QColor(0x5B, 0xE3, 0x6B), QColor(0x86, 0xF2, 0x93), QColor(0x2F, 0x9C, 0x3E) },
        // deep blue surfaces with a cyan accent
        { QStringLiteral("ocean"), QObject::tr("Ocean"), QColor(0x03, 0x05, 0x08), QColor(0x08, 0x0C, 0x12), QColor(0x0E, 0x14, 0x1C),
          QColor(0x15, 0x1D, 0x27), QColor(0x18, 0x21, 0x2C), QColor(0x26, 0x33, 0x42), QColor(0xF2, 0xF5, 0xF8), QColor(0x9C, 0xA6, 0xB2),
          QColor(0x5A, 0x66, 0x74), QColor(0x4F, 0xC3, 0xF7), QColor(0x86, 0xD9, 0xFF), QColor(0x1F, 0x88, 0xC0) },
    };
}

QString applyPalette(const QString& id)
{
    const auto all = palettes();
    Palette chosen = all.first();
    for (const auto& p : all) {
        if (p.id == id) {
            chosen = p;
        }
    }
    fluid = chosen.id == QStringLiteral("fluid");
    // with Fluid Glass every highlight stays in the violet family: no yellow dots
    gold = fluid ? QColor(0xC4, 0xB5, 0xFD) : QColor(0xFF, 0xC9, 0x4A);
    ink = chosen.ink;
    surface = chosen.surface;
    raised = chosen.raised;
    raisedHi = chosen.raisedHi;
    line = chosen.line;
    lineHi = chosen.lineHi;
    text = chosen.text;
    muted = chosen.muted;
    faint = chosen.faint;
    accent = chosen.accent;
    accentHi = chosen.accentHi;
    accentLo = chosen.accentLo;

    if (chosen.id == QStringLiteral("overworld")) {
        // sunset: deep blue up high, violet, then orange at the horizon; grass on dirt hills
        scene = { { QColor(0x2A, 0x3C, 0x9C), QColor(0x7A, 0x4F, 0xB8), QColor(0xE8, 0x70, 0x9A), QColor(0xFF, 0xB0, 0x6A) },
                  true,
                  { QColor(0x4B, 0x34, 0x6E), QColor(0x5A, 0x3B, 0x26), QColor(0x33, 0x22, 0x16) },
                  { 0.55, 0.9, 1.0 },
                  true };
    } else {
        // night: almost black, a little of the palette's surface color in the hills
        scene = { { QColor(0x07, 0x08, 0x0B), QColor(0x07, 0x09, 0x09), mix(chosen.ink, chosen.accentLo, 0.12),
                    mix(chosen.ink, chosen.accentLo, 0.08) },
                  false,
                  { mix(chosen.ink, chosen.surface, 0.8), mix(chosen.ink, Qt::black, 0.4), mix(chosen.ink, Qt::black, 0.8) },
                  { 0.12, 0.22, 0.5 },
                  false };
    }
    return chosen.id;
}

namespace {
// box blur, in place, on a 32-bit image: one horizontal and one vertical pass
void boxBlur(QImage& img, int radius)
{
    const int w = img.width(), h = img.height();
    QImage tmp(img.size(), img.format());
    for (int pass = 0; pass < 2; ++pass) {
        const QImage& src = pass == 0 ? img : tmp;
        QImage& dst = pass == 0 ? tmp : img;
        const int outer = pass == 0 ? h : w, inner = pass == 0 ? w : h;
        for (int o = 0; o < outer; ++o) {
            int sum[4] = { 0, 0, 0, 0 };
            const auto at = [&](int i) {
                const int c = qBound(0, i, inner - 1);
                return pass == 0 ? reinterpret_cast<const QRgb*>(src.constScanLine(o))[c] : reinterpret_cast<const QRgb*>(src.constScanLine(c))[o];
            };
            for (int i = -radius; i <= radius; ++i) {
                const QRgb c = at(i);
                sum[0] += qRed(c), sum[1] += qGreen(c), sum[2] += qBlue(c), sum[3] += qAlpha(c);
            }
            const int n = radius * 2 + 1;
            for (int i = 0; i < inner; ++i) {
                const QRgb value = qRgba(sum[0] / n, sum[1] / n, sum[2] / n, sum[3] / n);
                if (pass == 0) {
                    reinterpret_cast<QRgb*>(dst.scanLine(o))[i] = value;
                } else {
                    reinterpret_cast<QRgb*>(dst.scanLine(i))[o] = value;
                }
                const QRgb out = at(i - radius), in = at(i + radius + 1);
                sum[0] += qRed(in) - qRed(out), sum[1] += qGreen(in) - qGreen(out);
                sum[2] += qBlue(in) - qBlue(out), sum[3] += qAlpha(in) - qAlpha(out);
            }
        }
    }
}

QString wallpaperPath()
{
#ifdef Q_OS_WIN
    wchar_t path[MAX_PATH] = {};
    if (SystemParametersInfoW(SPI_GETDESKWALLPAPER, MAX_PATH, path, 0)) {
        return QString::fromWCharArray(path);
    }
#endif
    return {};
}

// the blurred wallpaper for a screen of this many pixels; made once per wallpaper and screen size
const QPixmap& glassFor(const QSize& screenPx)
{
    static QPixmap cache;
    static QString cacheKey;
    const QString path = wallpaperPath();
    const QFileInfo info(path);
    const QString key = QStringLiteral("%1|%2|%3x%4").arg(path).arg(info.lastModified().toMSecsSinceEpoch()).arg(screenPx.width()).arg(screenPx.height());
    if (key == cacheKey && !cache.isNull()) {
        return cache;
    }
    cacheKey = key;

    // blur a small copy (cheap and smooth), then scale it up to the full screen with smoothing: crisp at any resolution
    const QSize tiny = (screenPx / 10).expandedTo(QSize(64, 36));
    QImage img(path);
    if (img.isNull()) {
        // no wallpaper (a plain color, or not Windows): a dark violet gradient instead
        img = QImage(tiny, QImage::Format_ARGB32_Premultiplied);
        QPainter g(&img);
        QLinearGradient grad(0, 0, tiny.width(), tiny.height());
        grad.setColorAt(0.0, QColor(0x2A, 0x1E, 0x5C));
        grad.setColorAt(0.5, QColor(0x10, 0x0E, 0x22));
        grad.setColorAt(1.0, QColor(0x0B, 0x2A, 0x3E));
        g.fillRect(img.rect(), grad);
    } else {
        // like Windows' "Fill": cover the screen, centered
        img = img.scaled(tiny, Qt::KeepAspectRatioByExpanding, Qt::SmoothTransformation).convertToFormat(QImage::Format_ARGB32_Premultiplied);
        img = img.copy((img.width() - tiny.width()) / 2, (img.height() - tiny.height()) / 2, tiny.width(), tiny.height());
    }
    const int radius = qMax(4, tiny.width() / 40);
    for (int i = 0; i < 3; ++i) {
        boxBlur(img, radius);  // three box passes are close to a gaussian
    }
    // only the wallpaper's light and shape stay: its colors are almost all taken out, so the glass is always in the Yahu colors
    // (violet to blue, see paintGlass) whatever the wallpaper is, never orange or brown
    for (int y = 0; y < img.height(); ++y) {
        auto* line = reinterpret_cast<QRgb*>(img.scanLine(y));
        for (int x = 0; x < img.width(); ++x) {
            const QRgb c = line[x];
            const qreal l = 0.299 * qRed(c) + 0.587 * qGreen(c) + 0.114 * qBlue(c);
            const auto boost = [l](int v) { return qBound(0, int((l + (v - l) * 0.12) * 0.8), 255); };
            line[x] = qRgba(boost(qRed(c)), boost(qGreen(c)), boost(qBlue(c)), 255);
        }
    }
    cache = QPixmap::fromImage(img.scaled(screenPx, Qt::IgnoreAspectRatio, Qt::SmoothTransformation));
    return cache;
}
}  // namespace

namespace {
const QPixmap& grain()
{
    static QPixmap tile;
    if (tile.isNull()) {
        QImage img(128, 128, QImage::Format_ARGB32_Premultiplied);
        quint32 seed = 0x9E3779B9u;
        for (int y = 0; y < img.height(); ++y) {
            auto* line = reinterpret_cast<QRgb*>(img.scanLine(y));
            for (int x = 0; x < img.width(); ++x) {
                seed = seed * 1664525u + 1013904223u;
                const int v = (seed >> 24) & 0xFF;
                const int a = 6;  // very faint
                line[x] = qPremultiply(qRgba(v, v, v, a));
            }
        }
        tile = QPixmap::fromImage(img);
    }
    return tile;
}
}  // namespace

void paintGlass(QPainter& p, const QRect& target, const QWidget* w, qreal depth)
{
    const QScreen* screen = w->screen();
    if (!screen) {
        p.fillRect(target, ink);
        return;
    }
    const qreal dpr = screen->devicePixelRatio();
    const QRect sg = screen->geometry();
    const QPixmap& glass = glassFor(sg.size() * dpr);
    const QPoint global = w->mapToGlobal(target.topLeft()) - sg.topLeft();
    const QRectF source(global.x() * dpr, global.y() * dpr, target.width() * dpr, target.height() * dpr);
    p.save();
    p.setRenderHint(QPainter::SmoothPixmapTransform, true);
    p.drawPixmap(QRectF(target), glass, source);
    p.fillRect(target, withAlpha(QColor(0x06, 0x05, 0x10), depth));
    // the sheen is laid out over the whole screen, so the title bar, the rail and the page flow into each other
    const QPoint origin = w->mapFromGlobal(sg.topLeft());
    QLinearGradient sheen(QPointF(origin.x() + sg.width(), origin.y()), QPointF(origin.x(), origin.y() + sg.height()));
    sheen.setColorAt(0.0, withAlpha(accent, 0.34));
    sheen.setColorAt(0.5, withAlpha(QColor(0x3A, 0x2A, 0x8F), 0.26));
    sheen.setColorAt(1.0, withAlpha(QColor(0x1E, 0x6F, 0xD9), 0.30));
    p.fillRect(target, sheen);
    p.drawTiledPixmap(target, grain(), target.topLeft());
    p.restore();
}

namespace {
// the aurora for a window of this many pixels: deep navy with big soft lights in vivid colors; `blurred` is a softer copy
// used inside glass. Both are made from a small picture, blurred, then scaled up smoothly, so they are crisp at any size.
struct Aurora {
    QPixmap sharp, blurred;
    QSize size;
};
const Aurora& auroraFor(const QSize& px)
{
    static Aurora cache;
    if (cache.size == px && !cache.sharp.isNull()) {
        return cache;
    }
    cache.size = px;
    // painted with real gradients at the window's full pixel size: smooth and sharp on any screen, no scaled-up picture
    QImage img(px.expandedTo(QSize(1, 1)), QImage::Format_ARGB32_Premultiplied);
    {
        QPainter g(&img);
        g.setRenderHint(QPainter::Antialiasing, true);
        const qreal w = img.width(), h = img.height(), m = qMax(w, h);
        QLinearGradient base(0, 0, 0, h);
        base.setColorAt(0.0, QColor(0x0B, 0x0A, 0x12));
        base.setColorAt(1.0, QColor(0x06, 0x06, 0x09));
        g.fillRect(img.rect(), base);
        const auto blob = [&](qreal fx, qreal fy, qreal fr, QColor c, qreal a) {
            QRadialGradient rg(QPointF(w * fx, h * fy), m * fr);
            // many stops along a smooth curve, so the light fades out without rings
            for (int i = 0; i <= 12; ++i) {
                const qreal x = i / 12.0;
                rg.setColorAt(x, withAlpha(c, a * qPow(1.0 - x, 2.2)));
            }
            g.fillRect(img.rect(), rg);
        };
        // dark like Lunar: almost black, one wide calm violet light from above and a deep one low on the left
        blob(0.62, -0.25, 0.85, QColor(0x6D, 0x3B, 0xE8), 0.34);
        blob(-0.05, 1.15, 0.70, QColor(0x3B, 0x1A, 0x80), 0.30);
        // and a soft vignette that keeps the edges calm
        QRadialGradient vignette(QPointF(w * 0.5, h * 0.45), m * 0.75);
        vignette.setColorAt(0.6, withAlpha(Qt::black, 0.0));
        vignette.setColorAt(1.0, withAlpha(Qt::black, 0.35));
        g.fillRect(img.rect(), vignette);
    }
    cache.sharp = QPixmap::fromImage(img);
    cache.blurred = cache.sharp;  // the light is soft already
    return cache;
}

// where `target` (in w's coordinates) lies in the window's aurora, in device pixels
QRectF auroraSource(const QRectF& target, const QWidget* w, qreal dpr)
{
    const QPointF origin = QPointF(w->mapTo(w->window(), QPoint(0, 0)));
    return QRectF((target.left() + origin.x()) * dpr, (target.top() + origin.y()) * dpr, target.width() * dpr, target.height() * dpr);
}
}  // namespace

void paintAurora(QPainter& p, const QRectF& target, const QWidget* w)
{
    const QWidget* win = w->window();
    const qreal dpr = win->devicePixelRatioF();
    const Aurora& a = auroraFor(win->size() * dpr);
    p.save();
    p.setRenderHint(QPainter::SmoothPixmapTransform, true);
    p.drawPixmap(target, a.sharp, auroraSource(target, w, dpr));
    p.drawTiledPixmap(target, grain(), target.topLeft());
    p.restore();
}

void paintLiquidGlass(QPainter& p, const QRectF& r, qreal radius, const QWidget* w, qreal tint, const QColor& glow, bool shadow)
{
    p.save();
    p.setRenderHint(QPainter::Antialiasing, true);
    p.setRenderHint(QPainter::SmoothPixmapTransform, true);
    const QPainterPath shape = rounded(r, radius);

    if (shadow) {
        p.setPen(Qt::NoPen);
        for (int i = 1; i <= 6; ++i) {
            p.setBrush(withAlpha(Qt::black, 0.045));
            p.drawPath(rounded(r.adjusted(-i * 1.5, -i * 1.5 + 6, i * 1.5, i * 1.5 + 8), radius + i * 1.5));
        }
    }

    p.setClipPath(shape, Qt::IntersectClip);
    // refraction: the aurora behind the pane, a little magnified around its center, so the glass reads as a lens
    {
        const QWidget* win = w->window();
        const qreal dpr = win->devicePixelRatioF();
        const Aurora& a = auroraFor(win->size() * dpr);
        QRectF src = auroraSource(r, w, dpr);
        const qreal mx = src.width() * 0.035, my = src.height() * 0.035;
        src.adjust(mx, my, -mx, -my);
        p.drawPixmap(r, a.blurred, src);
    }
    // frosted tint and a white veil that makes it read as glass, not as a hole
    p.fillRect(r, withAlpha(QColor(0x08, 0x06, 0x18), tint));
    p.fillRect(r, withAlpha(Qt::white, 0.045));
    // sheen: light falling onto the top of the pane
    QLinearGradient sheen(r.topLeft(), QPointF(r.left(), r.top() + qMin(r.height(), 120.0)));
    sheen.setColorAt(0.0, withAlpha(Qt::white, 0.08));
    sheen.setColorAt(1.0, withAlpha(Qt::white, 0.0));
    p.fillRect(r, sheen);
    // the glowing inner edge (light bending at the rim of the lens)
    p.setBrush(Qt::NoBrush);
    for (int k = 0; k < 6; ++k) {
        p.setPen(QPen(withAlpha(glow.isValid() ? glow : QColor(Qt::white), 0.03 * (1.0 - k / 6.0)), 1.6));
        p.drawPath(rounded(r.adjusted(k + 1, k + 1, -k - 1, -k - 1), qMax(0.0, radius - k - 1)));
    }
    p.setClipping(false);

    // specular rim: bright where light hits (top left), dim on the sides, bright again at the bottom right
    QLinearGradient rim(r.topLeft(), r.bottomRight());
    const QColor rc = glow.isValid() ? mix(glow, Qt::white, 0.35) : QColor(Qt::white);
    rim.setColorAt(0.0, withAlpha(rc, 0.26));
    rim.setColorAt(0.28, withAlpha(rc, 0.08));
    rim.setColorAt(0.6, withAlpha(rc, 0.04));
    rim.setColorAt(1.0, withAlpha(rc, 0.14));
    p.setPen(QPen(QBrush(rim), 1.0));
    p.drawPath(rounded(r.adjusted(0.6, 0.6, -0.6, -0.6), radius));
    p.restore();
}

QPixmap frosted(const QPixmap& picture)
{
    if (picture.isNull()) {
        return picture;
    }
    // blurring a small copy is cheap, and scaling it back up smooths it further
    const QSize tiny = (picture.size() / 6).expandedTo(QSize(8, 8));
    QImage img = picture.toImage().scaled(tiny, Qt::IgnoreAspectRatio, Qt::SmoothTransformation).convertToFormat(QImage::Format_ARGB32_Premultiplied);
    for (int i = 0; i < 3; ++i) {
        boxBlur(img, 3);
    }
    QPixmap out = QPixmap::fromImage(img.scaled(picture.size(), Qt::IgnoreAspectRatio, Qt::SmoothTransformation));
    out.setDevicePixelRatio(picture.devicePixelRatio());
    return out;
}

QPixmap squareIcon(const QIcon& icon, int size, qreal dpr)
{
    static QHash<QString, QPixmap> cache;
    const QString key = QStringLiteral("%1/%2/%3").arg(icon.cacheKey()).arg(size).arg(dpr);
    if (const auto it = cache.constFind(key); it != cache.constEnd()) {
        return *it;
    }
    if (cache.size() > 400) {
        cache.clear();
    }
    QPixmap pm = icon.pixmap(QSize(size, size) * 2, dpr);
    if (pm.width() != pm.height() && !pm.isNull()) {
        const int side = qMin(pm.width(), pm.height());
        // a portrait keeps its upper part, that is where the face is
        pm = pm.copy((pm.width() - side) / 2, (pm.height() - side) / 4, side, side);
    }
    if (pm.width() > size * dpr) {
        pm = pm.scaled(QSize(size, size) * dpr, Qt::IgnoreAspectRatio, Qt::SmoothTransformation);
    }
    pm.setDevicePixelRatio(dpr);
    cache.insert(key, pm);
    return pm;
}

QString modCount(int n)
{
    return n == 1 ? QObject::tr("1 mod") : QObject::tr("%1 mods").arg(n);
}

QColor mix(const QColor& a, const QColor& b, qreal t)
{
    t = qBound(0.0, t, 1.0);
    return QColor::fromRgbF(a.redF() + (b.redF() - a.redF()) * t, a.greenF() + (b.greenF() - a.greenF()) * t,
                            a.blueF() + (b.blueF() - a.blueF()) * t, a.alphaF() + (b.alphaF() - a.alphaF()) * t);
}

QColor withAlpha(QColor color, qreal alpha)
{
    color.setAlphaF(qBound(0.0, alpha, 1.0));
    return color;
}

}  // namespace YahuStyle
