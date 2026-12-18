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
#include "YahuModPicker.h"

#include <QDir>
#include <climits>
#include <QFile>
#include <QHBoxLayout>
#include <QJsonArray>
#include <QJsonDocument>
#include <QJsonObject>
#include <QLabel>
#include <QLineEdit>
#include <QNetworkAccessManager>
#include <QNetworkReply>
#include <QPointer>
#include <QPushButton>
#include <QScrollArea>
#include <QTimer>
#include <QUrlQuery>
#include <QVBoxLayout>

#include "Application.h"
#include "BuildConfig.h"

#include "YahuStyle.h"

using namespace YahuStyle;

namespace {
const QString kModrinth = QStringLiteral("modrinth");
const QString kCurse = QStringLiteral("curseforge");
const QString kFabricApi = QStringLiteral("P7dR8mSH");  // Fabric API on Modrinth
constexpr int kResults = 14;

QString shortCount(qint64 n)
{
    if (n >= 1000000) {
        return QStringLiteral("%1M").arg(n / 1000000.0, 0, 'f', 1);
    }
    if (n >= 1000) {
        return QStringLiteral("%1k").arg(n / 1000);
    }
    return QString::number(n);
}

// CurseForge's numbers for the mod loaders
QString curseLoader(const QString& loader)
{
    if (loader == QLatin1String("forge")) {
        return QStringLiteral("1");
    }
    if (loader == QLatin1String("quilt")) {
        return QStringLiteral("5");
    }
    if (loader == QLatin1String("neoforge")) {
        return QStringLiteral("6");
    }
    return QStringLiteral("4");  // fabric
}

// the loaders a mod may be built for to run here (Quilt runs Fabric mods too)
QString modrinthLoaders(const QString& loader)
{
    return loader == QLatin1String("quilt") ? QStringLiteral("[\"quilt\",\"fabric\"]") : QStringLiteral("[\"%1\"]").arg(loader);
}

bool safeFileName(const QString& name)
{
    return !name.isEmpty() && !name.contains(QLatin1Char('/')) && !name.contains(QLatin1Char('\\')) && name != QLatin1String("..") &&
           name.endsWith(QLatin1String(".jar"), Qt::CaseInsensitive);
}
}  // namespace

YahuModPicker::YahuModPicker(QWidget* parent) : QWidget(parent)
{
    auto* layout = new QVBoxLayout(this);
    layout->setContentsMargins(0, 0, 0, 0);
    layout->setSpacing(8);

    m_search = new QLineEdit(this);
    m_search->setPlaceholderText(tr("Search any mod, e.g. Sodium, Iris, JourneyMap…"));
    m_search->setClearButtonEnabled(true);
    layout->addWidget(m_search);

    m_picked = new QLabel(this);
    m_picked->setTextFormat(Qt::RichText);
    m_picked->setWordWrap(true);
    m_picked->hide();
    connect(m_picked, &QLabel::linkActivated, this, [this](const QString& link) {
        const int index = link.toInt();
        if (index >= 0 && index < m_picks.size()) {
            m_picks.removeAt(index);
            refreshPicksLabel();
            rebuild();
            emit picksChanged();
        }
    });
    layout->addWidget(m_picked);

    auto* scroll = new QScrollArea(this);
    scroll->setWidgetResizable(true);
    scroll->setFrameShape(QFrame::NoFrame);
    scroll->setFixedHeight(300);
    scroll->setHorizontalScrollBarPolicy(Qt::ScrollBarAlwaysOff);
    scroll->setStyleSheet(QStringLiteral("QScrollArea { background: rgba(0,0,0,0.18); border-radius: 14px; }"
                                         "QScrollArea > QWidget > QWidget { background: transparent; }"));
    m_list = new QWidget(scroll);
    m_rows = new QVBoxLayout(m_list);
    m_rows->setContentsMargins(8, 8, 8, 8);
    m_rows->setSpacing(2);
    m_info = new QLabel(m_list);
    m_info->setProperty("yahuHint", true);
    m_info->setAlignment(Qt::AlignCenter);
    m_rows->addWidget(m_info);
    m_rows->addStretch(1);
    scroll->setWidget(m_list);
    layout->addWidget(scroll);

    m_debounce = new QTimer(this);
    m_debounce->setSingleShot(true);
    m_debounce->setInterval(350);
    connect(m_debounce, &QTimer::timeout, this, &YahuModPicker::search);
    connect(m_search, &QLineEdit::textChanged, m_debounce, qOverload<>(&QTimer::start));
}

QNetworkReply* YahuModPicker::get(const QString& url, bool curseforge)
{
    QNetworkRequest request{ QUrl(url) };
    request.setHeader(QNetworkRequest::UserAgentHeader, BuildConfig.USER_AGENT);
    request.setAttribute(QNetworkRequest::RedirectPolicyAttribute, QNetworkRequest::NoLessSafeRedirectPolicy);
    request.setTransferTimeout(60000);
    if (curseforge) {
        request.setRawHeader("x-api-key", APPLICATION->getFlameAPIKey().toUtf8());
    }
    return APPLICATION->network()->get(request);
}

void YahuModPicker::setTarget(const QString& version, const QString& loader)
{
    if (version == m_version && loader == m_loader) {
        return;
    }
    m_version = version;
    m_loader = loader;
    m_search->setEnabled(!loader.isEmpty());
    search();
}

void YahuModPicker::search()
{
    if (m_version.isEmpty()) {
        return;
    }
    const int generation = ++m_generation;
    if (m_loader.isEmpty()) {
        // plain Minecraft runs no mods
        m_results.clear();
        m_pending = 0;
        rebuild();
        m_info->setText(tr("Pick a mod loader above to add mods."));
        return;
    }
    const QString text = m_search->text().trimmed();
    m_modrinth.clear();
    m_curse.clear();
    m_pending = 0;
    m_info->setText(tr("Searching…"));
    m_info->show();

    // Modrinth: Fabric mods for exactly this version; the most downloaded ones when nothing is typed
    {
        QUrlQuery q;
        q.addQueryItem(QStringLiteral("query"), text);
        q.addQueryItem(QStringLiteral("limit"), QString::number(kResults));
        q.addQueryItem(QStringLiteral("index"), text.isEmpty() ? QStringLiteral("downloads") : QStringLiteral("relevance"));
        q.addQueryItem(QStringLiteral("facets"),
                       QStringLiteral("[[\"project_type:mod\"],[\"categories:%2\"],[\"versions:%1\"]]").arg(m_version, m_loader));
        QUrl url(QStringLiteral("https://api.modrinth.com/v2/search"));
        url.setQuery(q);
        auto* reply = get(url.toString(QUrl::FullyEncoded));
        ++m_pending;
        connect(reply, &QNetworkReply::finished, this, [this, reply, generation] {
            reply->deleteLater();
            if (generation != m_generation) {
                return;
            }
            if (reply->error() == QNetworkReply::NoError) {
                for (const auto& v : QJsonDocument::fromJson(reply->readAll()).object().value(QStringLiteral("hits")).toArray()) {
                    const auto o = v.toObject();
                    m_modrinth << Mod{ kModrinth,
                                       o.value(QStringLiteral("project_id")).toString(),
                                       o.value(QStringLiteral("slug")).toString(),
                                       o.value(QStringLiteral("title")).toString(),
                                       o.value(QStringLiteral("description")).toString(),
                                       o.value(QStringLiteral("icon_url")).toString(),
                                       qint64(o.value(QStringLiteral("downloads")).toDouble()) };
                }
            }
            --m_pending;
            searchFinished();
        });
    }

    // CurseForge: the same, for the mods that are only there
    if (!APPLICATION->getFlameAPIKey().isEmpty()) {
        QUrlQuery q;
        q.addQueryItem(QStringLiteral("gameId"), QStringLiteral("432"));
        q.addQueryItem(QStringLiteral("classId"), QStringLiteral("6"));
        q.addQueryItem(QStringLiteral("searchFilter"), text);
        q.addQueryItem(QStringLiteral("gameVersion"), m_version);
        q.addQueryItem(QStringLiteral("modLoaderType"), curseLoader(m_loader));
        q.addQueryItem(QStringLiteral("sortField"), text.isEmpty() ? QStringLiteral("6") : QStringLiteral("2"));
        q.addQueryItem(QStringLiteral("sortOrder"), QStringLiteral("desc"));
        q.addQueryItem(QStringLiteral("pageSize"), QString::number(kResults));
        QUrl url(QStringLiteral("https://api.curseforge.com/v1/mods/search"));
        url.setQuery(q);
        auto* reply = get(url.toString(QUrl::FullyEncoded), true);
        ++m_pending;
        connect(reply, &QNetworkReply::finished, this, [this, reply, generation] {
            reply->deleteLater();
            if (generation != m_generation) {
                return;
            }
            if (reply->error() == QNetworkReply::NoError) {
                for (const auto& v : QJsonDocument::fromJson(reply->readAll()).object().value(QStringLiteral("data")).toArray()) {
                    const auto o = v.toObject();
                    m_curse << Mod{ kCurse,
                                    QString::number(qint64(o.value(QStringLiteral("id")).toDouble())),
                                    o.value(QStringLiteral("slug")).toString(),
                                    o.value(QStringLiteral("name")).toString(),
                                    o.value(QStringLiteral("summary")).toString(),
                                    o.value(QStringLiteral("logo")).toObject().value(QStringLiteral("thumbnailUrl")).toString(),
                                    qint64(o.value(QStringLiteral("downloadCount")).toDouble()) };
                }
            }
            --m_pending;
            searchFinished();
        });
    }
}

void YahuModPicker::searchFinished()
{
    if (m_pending > 0) {
        return;
    }
    // one list: Modrinth first, then CurseForge mods that are not on it already
    m_results = m_modrinth;
    QSet<QString> have;
    for (const auto& m : m_modrinth) {
        have << m.slug.toLower() << m.title.toLower();
    }
    for (const auto& m : m_curse) {
        if (!have.contains(m.slug.toLower()) && !have.contains(m.title.toLower())) {
            m_results << m;
        }
    }
    if (m_search->text().trimmed().isEmpty()) {
        std::stable_sort(m_results.begin(), m_results.end(), [](const Mod& a, const Mod& b) { return a.downloads > b.downloads; });
    }
    rebuild();
}

void YahuModPicker::rebuild()
{
    // drop the old rows (all but the info label and the stretch)
    while (m_rows->count() > 2) {
        QLayoutItem* item = m_rows->takeAt(1);
        if (item->widget()) {
            item->widget()->deleteLater();
        }
        delete item;
    }
    if (m_results.isEmpty()) {
        m_info->setText(m_loader.isEmpty() ? tr("Pick a mod loader above to add mods.")
                        : m_pending > 0    ? tr("Searching…")
                                           : tr("No mods found for Minecraft %1.").arg(m_version));
        m_info->show();
        return;
    }
    m_info->hide();

    int at = 1;
    for (const Mod& mod : m_results) {
        auto* row = new QWidget(m_list);
        auto* h = new QHBoxLayout(row);
        h->setContentsMargins(6, 6, 6, 6);
        h->setSpacing(12);

        auto* icon = new QLabel(row);
        icon->setFixedSize(40, 40);
        icon->setStyleSheet(QStringLiteral("background: rgba(255,255,255,0.06); border-radius: 10px;"));
        loadIcon(mod.iconUrl, icon);
        h->addWidget(icon);

        auto* texts = new QVBoxLayout;
        texts->setSpacing(1);
        auto* title = new QLabel(mod.title, row);
        QFont f = title->font();
        f.setWeight(QFont::DemiBold);
        title->setFont(f);
        texts->addWidget(title);
        auto* summary = new QLabel(row);
        summary->setProperty("yahuHint", true);
        summary->setText(summary->fontMetrics().elidedText(mod.summary, Qt::ElideRight, 380));
        summary->setToolTip(mod.summary);
        texts->addWidget(summary);
        h->addLayout(texts, 1);

        auto* count = new QLabel(shortCount(mod.downloads), row);
        count->setToolTip(tr("%n downloads", nullptr, int(qMin<qint64>(mod.downloads, INT_MAX))));
        count->setProperty("yahuHint", true);
        h->addWidget(count);

        bool picked = false;
        for (const auto& p : m_picks) {
            picked |= p.source == mod.source && p.id == mod.id;
        }
        auto* add = new QPushButton(picked ? tr("Added") : tr("Add"), row);
        add->setObjectName(QStringLiteral("yahuAdd"));
        add->setCheckable(true);
        add->setChecked(picked);
        add->setCursor(Qt::PointingHandCursor);
        add->setFixedWidth(84);
        connect(add, &QPushButton::clicked, this, [this, mod] { togglePick(mod); });
        h->addWidget(add);

        m_rows->insertWidget(at++, row);
    }
}

void YahuModPicker::togglePick(const Mod& mod)
{
    for (int i = 0; i < m_picks.size(); ++i) {
        if (m_picks[i].source == mod.source && m_picks[i].id == mod.id) {
            m_picks.removeAt(i);
            refreshPicksLabel();
            rebuild();
            emit picksChanged();
            return;
        }
    }
    m_picks << mod;
    refreshPicksLabel();
    rebuild();
    emit picksChanged();
}

void YahuModPicker::refreshPicksLabel()
{
    if (m_picks.isEmpty()) {
        m_picked->hide();
        return;
    }
    QStringList parts;
    for (int i = 0; i < m_picks.size(); ++i) {
        parts << QStringLiteral("<a href=\"%1\" style=\"color:#C4B5FD; text-decoration:none;\">%2&nbsp;&#x2715;</a>")
                     .arg(i)
                     .arg(m_picks[i].title.toHtmlEscaped());
    }
    m_picked->setText(tr("Added (%1): ").arg(m_picks.size()) + parts.join(QStringLiteral(" &nbsp; ")));
    m_picked->show();
}

void YahuModPicker::loadIcon(const QString& url, QLabel* target)
{
    if (url.isEmpty()) {
        return;
    }
    const auto show = [target](const QPixmap& pm) {
        const qreal dpr = target->devicePixelRatioF();
        QPixmap scaled = pm.scaled(QSize(40, 40) * dpr, Qt::KeepAspectRatio, Qt::SmoothTransformation);
        scaled.setDevicePixelRatio(dpr);
        target->setPixmap(scaled);
        target->setAlignment(Qt::AlignCenter);
    };
    if (m_icons.contains(url)) {
        show(m_icons.value(url));
        return;
    }
    auto* reply = get(url);
    QPointer<QLabel> guard(target);
    connect(reply, &QNetworkReply::finished, this, [this, reply, url, guard, show] {
        reply->deleteLater();
        QPixmap pm;
        if (reply->error() != QNetworkReply::NoError || !pm.loadFromData(reply->readAll())) {
            return;
        }
        m_icons.insert(url, pm);
        if (guard) {
            show(pm);
        }
    });
}

// ---- downloading

void YahuModPicker::download(const QString& dir, bool withFabricApi)
{
    m_dir = dir;
    m_queue.clear();
    m_seen.clear();
    m_missing.clear();
    m_done = 0;
    m_running = true;
    if (withFabricApi) {
        // Fabric API first: the Yahu mods and most Fabric mods need it
        m_queue << Job{ kModrinth, kFabricApi, QStringLiteral("Fabric API") };
    }
    for (const auto& p : m_picks) {
        m_queue << Job{ p.source, p.id, p.title };
    }
    QDir().mkpath(dir);
    next();
}

void YahuModPicker::cancel()
{
    m_running = false;
    m_queue.clear();
    if (m_reply) {
        m_reply->abort();
    }
}

void YahuModPicker::fail(const QString& text)
{
    m_running = false;
    emit finished(text);
}

void YahuModPicker::next()
{
    if (!m_running) {
        return;
    }
    if (m_queue.isEmpty()) {
        m_running = false;
        emit finished(m_missing.isEmpty() ? QString()
                                          : tr("No version for Minecraft %1: %2. Remove it and try again.")
                                                .arg(m_version, m_missing.join(QStringLiteral(", "))));
        return;
    }
    const Job job = m_queue.takeFirst();
    const QString key = job.source + QLatin1Char(':') + job.id;
    if (m_seen.contains(key)) {
        next();
        return;
    }
    m_seen << key;
    emit progress(tr("Downloading %1…").arg(job.title.isEmpty() ? tr("mods") : job.title));

    const bool curse = job.source == kCurse;
    // 1. what it is (its slug, so a mod required from both sites comes only once)
    const QString infoUrl = curse ? QStringLiteral("https://api.curseforge.com/v1/mods/%1").arg(job.id)
                                  : QStringLiteral("https://api.modrinth.com/v2/project/%1").arg(job.id);
    m_reply = get(infoUrl, curse);
    connect(m_reply, &QNetworkReply::finished, this, [this, reply = m_reply, job, curse] {
        reply->deleteLater();
        m_reply = nullptr;
        if (!m_running) {
            return;
        }
        QJsonObject info = QJsonDocument::fromJson(reply->readAll()).object();
        if (curse) {
            info = info.value(QStringLiteral("data")).toObject();
        }
        const QString slug = info.value(QStringLiteral("slug")).toString().toLower();
        const QString title = curse ? info.value(QStringLiteral("name")).toString() : info.value(QStringLiteral("title")).toString();
        const QString name = title.isEmpty() ? job.title : title;
        if (!slug.isEmpty()) {
            if (m_seen.contains(QStringLiteral("slug:") + slug)) {
                next();
                return;
            }
            m_seen << QStringLiteral("slug:") + slug;
        }

        // 2. the newest Fabric build for this Minecraft version
        QString filesUrl;
        if (curse) {
            filesUrl = QStringLiteral("https://api.curseforge.com/v1/mods/%1/files?gameVersion=%2&modLoaderType=%3&pageSize=20")
                           .arg(job.id, QString::fromUtf8(QUrl::toPercentEncoding(m_version)), curseLoader(m_loader));
        } else {
            QUrl url(QStringLiteral("https://api.modrinth.com/v2/project/%1/version").arg(job.id));
            QUrlQuery q;
            q.addQueryItem(QStringLiteral("loaders"), modrinthLoaders(m_loader));
            q.addQueryItem(QStringLiteral("game_versions"), QStringLiteral("[\"%1\"]").arg(m_version));
            url.setQuery(q);
            filesUrl = url.toString(QUrl::FullyEncoded);
        }
        m_reply = get(filesUrl, curse);
        connect(m_reply, &QNetworkReply::finished, this, [this, reply = m_reply, curse, name] {
            reply->deleteLater();
            m_reply = nullptr;
            if (!m_running) {
                return;
            }
            QString fileName, fileUrl;
            const QJsonDocument doc = QJsonDocument::fromJson(reply->readAll());
            if (curse) {
                QJsonObject best;
                for (const auto& v : doc.object().value(QStringLiteral("data")).toArray()) {
                    const auto o = v.toObject();
                    if (best.isEmpty() || o.value(QStringLiteral("fileDate")).toString() > best.value(QStringLiteral("fileDate")).toString()) {
                        best = o;
                    }
                }
                if (!best.isEmpty()) {
                    fileName = best.value(QStringLiteral("fileName")).toString();
                    fileUrl = best.value(QStringLiteral("downloadUrl")).toString();
                    if (fileUrl.isEmpty()) {
                        // some authors hide the link from the API; the file is still on the CDN under its id
                        const qint64 id = qint64(best.value(QStringLiteral("id")).toDouble());
                        fileUrl = QStringLiteral("https://edge.forgecdn.net/files/%1/%2/%3")
                                      .arg(id / 1000)
                                      .arg(id % 1000)
                                      .arg(QString::fromUtf8(QUrl::toPercentEncoding(fileName)));
                    }
                    for (const auto& d : best.value(QStringLiteral("dependencies")).toArray()) {
                        const auto o = d.toObject();
                        if (o.value(QStringLiteral("relationType")).toInt() == 3) {
                            m_queue << Job{ kCurse, QString::number(qint64(o.value(QStringLiteral("modId")).toDouble())), {} };
                        }
                    }
                }
            } else {
                const QJsonArray versions = doc.array();
                if (!versions.isEmpty()) {
                    const QJsonObject version = versions.first().toObject();
                    QJsonObject file;
                    for (const auto& f : version.value(QStringLiteral("files")).toArray()) {
                        if (file.isEmpty() || f.toObject().value(QStringLiteral("primary")).toBool()) {
                            file = f.toObject();
                        }
                    }
                    fileName = file.value(QStringLiteral("filename")).toString();
                    fileUrl = file.value(QStringLiteral("url")).toString();
                    for (const auto& d : version.value(QStringLiteral("dependencies")).toArray()) {
                        const auto o = d.toObject();
                        const QString project = o.value(QStringLiteral("project_id")).toString();
                        if (o.value(QStringLiteral("dependency_type")).toString() == QLatin1String("required") && !project.isEmpty()) {
                            m_queue << Job{ kModrinth, project, {} };
                        }
                    }
                }
            }
            if (!safeFileName(fileName) || fileUrl.isEmpty()) {
                m_missing << name;
                next();
                return;
            }

            // 3. the file itself
            m_reply = get(fileUrl);
            connect(m_reply, &QNetworkReply::finished, this, [this, reply = m_reply, fileName, name] {
                reply->deleteLater();
                m_reply = nullptr;
                if (!m_running) {
                    return;
                }
                if (reply->error() != QNetworkReply::NoError) {
                    fail(tr("Downloading %1 failed: %2").arg(name, reply->errorString()));
                    return;
                }
                const QByteArray jar = reply->readAll();
                QFile out(QDir(m_dir).filePath(fileName));
                if (!out.open(QIODevice::WriteOnly) || out.write(jar) != jar.size()) {
                    fail(tr("Could not save %1.").arg(fileName));
                    return;
                }
                ++m_done;
                next();
            });
        });
    });
}
