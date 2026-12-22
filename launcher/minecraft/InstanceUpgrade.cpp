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
#include "InstanceUpgrade.h"

#include <QCryptographicHash>
#include <QDir>
#include <QFile>
#include <QFileInfo>
#include <QFutureWatcher>
#include <QJsonArray>
#include <QJsonDocument>
#include <QNetworkAccessManager>
#include <QNetworkReply>
#include <QRegularExpression>
#include <QUrl>
#include <QUrlQuery>
#include <QtConcurrent>

#include "Application.h"
#include "BuildConfig.h"
#include "minecraft/YahuMods.h"
#include "minecraft/mod/MetadataHandler.h"
#include "modplatform/flame/FlameModIndex.h"
#include "modplatform/helpers/HashUtils.h"
#include "modplatform/modrinth/ModrinthPackIndex.h"

namespace {
const QString kModrinth = QStringLiteral("https://api.modrinth.com/v2");
const QString kCurse = QStringLiteral("https://api.curseforge.com/v1");
const QString kDisabled = QStringLiteral(".disabled");
constexpr int kParallelDownloads = 6;

QString baseName(const QString& file)
{
    return file.endsWith(kDisabled) ? file.chopped(kDisabled.size()) : file;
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

// "sodium-fabric-0.9.2+mc26.3.jar" -> "sodium-fabric-0.9.2+mc26.3"
QString plainTitle(const QString& file)
{
    return QFileInfo(baseName(file)).completeBaseName();
}

QByteArray toBody(const QJsonObject& o)
{
    return QJsonDocument(o).toJson(QJsonDocument::Compact);
}

QJsonObject primaryFile(const QJsonObject& version)
{
    QJsonObject file;
    for (const auto& f : version.value(QStringLiteral("files")).toArray()) {
        if (file.isEmpty() || f.toObject().value(QStringLiteral("primary")).toBool()) {
            file = f.toObject();
        }
    }
    return file;
}
}  // namespace

InstanceUpgrade::InstanceUpgrade(QObject* parent) : QObject(parent) {}

bool InstanceUpgrade::safeFileName(const QString& name)
{
    return !name.isEmpty() && !name.contains(QLatin1Char('/')) && !name.contains(QLatin1Char('\\')) && !name.contains(QLatin1Char(':')) &&
           name.endsWith(QLatin1String(".jar"), Qt::CaseInsensitive);
}

QStringList InstanceUpgrade::loaders() const
{
    // Quilt runs Fabric mods too
    return m_loader == QLatin1String("quilt") ? QStringList{ QStringLiteral("quilt"), QStringLiteral("fabric") } : QStringList{ m_loader };
}

void InstanceUpgrade::setKeep(int index, bool keep)
{
    if (index >= 0 && index < m_mods.size()) {
        m_mods[index].keep = keep;
    }
}

int InstanceUpgrade::count(State state) const
{
    return int(std::count_if(m_mods.begin(), m_mods.end(), [state](const Mod& m) { return m.state == state; }));
}

int InstanceUpgrade::turnedOff() const
{
    if (m_sameVersion) {
        return 0;
    }
    return int(std::count_if(m_mods.begin(), m_mods.end(), [](const Mod& m) {
        return (m.state == State::Missing || m.state == State::Unknown) && m.enabled() && !m.keep;
    }));
}

void InstanceUpgrade::cancel()
{
    ++m_generation;
    m_queue.clear();
    m_running = 0;
    const auto replies = m_replies;
    m_replies.clear();
    for (auto* reply : replies) {
        reply->abort();
    }
}

void InstanceUpgrade::request(const QString& url, const QByteArray& body, bool curse, Answer answer)
{
    QNetworkRequest request{ QUrl(url) };
    request.setHeader(QNetworkRequest::UserAgentHeader, BuildConfig.USER_AGENT);
    request.setAttribute(QNetworkRequest::RedirectPolicyAttribute, QNetworkRequest::NoLessSafeRedirectPolicy);
    request.setTransferTimeout(60000);
    if (curse) {
        request.setRawHeader("x-api-key", APPLICATION->getFlameAPIKey().toUtf8());
    }
    QNetworkReply* reply = nullptr;
    if (body.isNull()) {
        reply = APPLICATION->network()->get(request);
    } else {
        request.setHeader(QNetworkRequest::ContentTypeHeader, QStringLiteral("application/json"));
        reply = APPLICATION->network()->post(request, body);
    }
    m_replies << reply;
    const int generation = m_generation;
    connect(reply, &QNetworkReply::finished, this, [this, reply, generation, answer] {
        reply->deleteLater();
        m_replies.removeAll(reply);
        if (generation == m_generation) {
            const bool ok = reply->error() == QNetworkReply::NoError;
            answer(ok ? reply->readAll() : QByteArray(), ok ? QString() : reply->errorString());
        }
    });
}

// ---- finding out what fits

void InstanceUpgrade::check(const QString& modsDir, const QString& minecraft, const QString& loader, bool sameVersion)
{
    cancel();
    m_modsDir = modsDir;
    m_minecraft = minecraft;
    m_loader = loader;
    m_sameVersion = sameVersion;
    m_mods.clear();
    m_error.clear();
    m_seenDependencies.clear();

    QStringList toHash;
    for (const QFileInfo& f : QDir(modsDir).entryInfoList({ QStringLiteral("*.jar"), QStringLiteral("*.jar.disabled") }, QDir::Files, QDir::Name)) {
        if (baseName(f.fileName()) == YahuMods::kJarName) {
            continue;  // the launcher keeps that one up to date itself
        }
        Mod mod;
        mod.file = f.fileName();
        mod.title = plainTitle(f.fileName());
        m_mods << mod;
        if (!m_sha1.contains(f.fileName())) {
            toHash << f.fileName();
        }
    }
    if (m_mods.isEmpty()) {
        finishCheck();
        return;
    }
    emit progress(tr("Looking at the mods…"), 0, 0);
    if (toHash.isEmpty()) {
        identify();
        return;
    }

    struct Hashes {
        QString file, sha1, murmur;
    };
    auto* watcher = new QFutureWatcher<Hashes>(this);
    const int generation = m_generation;
    connect(watcher, &QFutureWatcher<Hashes>::finished, this, [this, watcher, generation] {
        watcher->deleteLater();
        for (const Hashes& h : watcher->future().results()) {
            m_sha1.insert(h.file, h.sha1);
            m_murmur.insert(h.file, h.murmur);
        }
        if (generation == m_generation) {
            identify();
        }
    });
    watcher->setFuture(QtConcurrent::mapped(toHash, std::function<Hashes(const QString&)>([modsDir](const QString& file) {
        const QString path = QDir(modsDir).filePath(file);
        return Hashes{ file, Hashing::hash(path, Hashing::Algorithm::Sha1), Hashing::hash(path, Hashing::Algorithm::Murmur2) };
    })));
}

void InstanceUpgrade::identify()
{
    QJsonArray hashes;
    for (const auto& mod : m_mods) {
        hashes << m_sha1.value(mod.file);
    }
    const QByteArray body = toBody({ { QStringLiteral("hashes"), hashes }, { QStringLiteral("algorithm"), QStringLiteral("sha1") } });
    request(kModrinth + QStringLiteral("/version_files"), body, false, [this](const QByteArray& data, const QString& error) {
        if (!error.isEmpty()) {
            m_error = tr("Modrinth can't be reached: %1").arg(error);
            finishCheck();
            return;
        }
        const QJsonObject found = QJsonDocument::fromJson(data).object();
        for (auto& mod : m_mods) {
            const QJsonObject version = found.value(m_sha1.value(mod.file)).toObject();
            if (!version.isEmpty()) {
                m_current.insert(mod.file, version);
                mod.projectId = version.value(QStringLiteral("project_id")).toString();
                mod.oldVersion = version.value(QStringLiteral("version_number")).toString();
                mod.state = State::Missing;
            }
        }
        findUpdates();
    });
}

void InstanceUpgrade::useModrinth(Mod& mod, const QJsonObject& version)
{
    const QJsonObject file = primaryFile(version);
    const QString name = file.value(QStringLiteral("filename")).toString();
    const QString url = file.value(QStringLiteral("url")).toString();
    if (!safeFileName(name) || url.isEmpty()) {
        return;
    }
    mod.curse = false;
    mod.projectId = version.value(QStringLiteral("project_id")).toString();
    mod.newVersion = version.value(QStringLiteral("version_number")).toString();
    mod.newFile = name;
    mod.url = url;
    mod.sha1 = file.value(QStringLiteral("hashes")).toObject().value(QStringLiteral("sha1")).toString();
    mod.version = version;
    mod.state = mod.file.isEmpty() ? State::Added : State::Update;
}

void InstanceUpgrade::findUpdates()
{
    QJsonArray hashes;
    for (const auto& mod : m_mods) {
        if (mod.state != State::Unknown) {
            hashes << m_sha1.value(mod.file);
        }
    }
    if (hashes.isEmpty()) {
        findOnCurseForge();
        return;
    }
    emit progress(tr("Looking for builds for Minecraft %1…").arg(m_minecraft), 0, 0);
    const QByteArray body = toBody({ { QStringLiteral("hashes"), hashes },
                                     { QStringLiteral("algorithm"), QStringLiteral("sha1") },
                                     { QStringLiteral("loaders"), QJsonArray::fromStringList(loaders()) },
                                     { QStringLiteral("game_versions"), QJsonArray{ m_minecraft } } });
    request(kModrinth + QStringLiteral("/version_files/update"), body, false, [this](const QByteArray& data, const QString& error) {
        if (!error.isEmpty()) {
            m_error = tr("Modrinth can't be reached: %1").arg(error);
            finishCheck();
            return;
        }
        const QJsonObject found = QJsonDocument::fromJson(data).object();
        for (auto& mod : m_mods) {
            const QString hash = m_sha1.value(mod.file);
            const QJsonObject version = found.value(hash).toObject();
            const QJsonObject current = m_current.value(mod.file);
            if (current.isEmpty()) {
                continue;
            }
            const bool installedFits = current.value(QStringLiteral("game_versions")).toArray().contains(m_minecraft);
            if (version.isEmpty()) {
                if (installedFits) {
                    mod.state = State::Fits;
                }
                continue;
            }
            // never step back to an older build when the installed one fits already
            const bool newer = version.value(QStringLiteral("date_published")).toString() > current.value(QStringLiteral("date_published")).toString();
            if (version.value(QStringLiteral("id")) == current.value(QStringLiteral("id")) || (installedFits && !newer)) {
                mod.state = State::Fits;
                mod.newVersion = mod.oldVersion;
            } else {
                useModrinth(mod, version);
            }
        }
        findOnCurseForge();
    });
}

void InstanceUpgrade::findOnCurseForge()
{
    QJsonArray prints;
    for (const auto& mod : m_mods) {
        if (mod.state == State::Missing || mod.state == State::Unknown) {
            prints << m_murmur.value(mod.file).toLongLong();
        }
    }
    if (prints.isEmpty() || APPLICATION->getFlameAPIKey().isEmpty()) {
        loadTitles();
        return;
    }
    // CurseForge only helps out; if it can't be reached the Modrinth answers still count
    request(kCurse + QStringLiteral("/fingerprints/432"), toBody({ { QStringLiteral("fingerprints"), prints } }), true,
            [this](const QByteArray& data, const QString&) {
                QHash<QString, QJsonObject> files;
                for (const auto& m : QJsonDocument::fromJson(data).object().value(QStringLiteral("data")).toObject().value(QStringLiteral("exactMatches")).toArray()) {
                    const QJsonObject file = m.toObject().value(QStringLiteral("file")).toObject();
                    files.insert(QString::number(qint64(file.value(QStringLiteral("fileFingerprint")).toDouble())), file);
                }
                for (auto& mod : m_mods) {
                    if (mod.state != State::Missing && mod.state != State::Unknown) {
                        continue;
                    }
                    const QJsonObject file = files.value(m_murmur.value(mod.file));
                    if (file.isEmpty()) {
                        continue;
                    }
                    mod.curse = true;
                    mod.state = State::Missing;
                    mod.projectId = QString::number(qint64(file.value(QStringLiteral("modId")).toDouble()));
                    mod.version = file;  // until a better one is found: the installed one
                    if (mod.oldVersion.isEmpty()) {
                        mod.oldVersion = file.value(QStringLiteral("displayName")).toString();
                    }
                }
                findCurseFiles();
            });
}

void InstanceUpgrade::findCurseFiles()
{
    m_pending = 0;
    for (int i = 0; i < m_mods.size(); ++i) {
        if (!m_mods[i].curse || m_mods[i].state != State::Missing) {
            continue;
        }
        ++m_pending;
        const QString url = kCurse + QStringLiteral("/mods/%1/files?gameVersion=%2&modLoaderType=%3&pageSize=30")
                                         .arg(m_mods[i].projectId, QString::fromUtf8(QUrl::toPercentEncoding(m_minecraft)), curseLoader(m_loader));
        request(url, {}, true, [this, i](const QByteArray& data, const QString&) {
            Mod& mod = m_mods[i];
            QJsonObject best;
            for (const auto& v : QJsonDocument::fromJson(data).object().value(QStringLiteral("data")).toArray()) {
                const auto o = v.toObject();
                if (best.isEmpty() || o.value(QStringLiteral("fileDate")).toString() > best.value(QStringLiteral("fileDate")).toString()) {
                    best = o;
                }
            }
            const QString name = best.value(QStringLiteral("fileName")).toString();
            const bool installedFits = mod.version.value(QStringLiteral("gameVersions")).toArray().contains(m_minecraft);
            const bool newer = best.value(QStringLiteral("fileDate")).toString() > mod.version.value(QStringLiteral("fileDate")).toString();
            if (installedFits && !newer) {
                mod.state = State::Fits;
            } else if (safeFileName(name)) {
                mod.state = State::Update;
                mod.newVersion = best.value(QStringLiteral("displayName")).toString();
                mod.newFile = name;
                mod.url = best.value(QStringLiteral("downloadUrl")).toString();
                if (mod.url.isEmpty()) {
                    // some authors hide the link from the API; the file is still on the CDN under its id
                    const qint64 id = qint64(best.value(QStringLiteral("id")).toDouble());
                    mod.url = QStringLiteral("https://edge.forgecdn.net/files/%1/%2/%3")
                                  .arg(id / 1000)
                                  .arg(id % 1000)
                                  .arg(QString::fromUtf8(QUrl::toPercentEncoding(name)));
                }
                for (const auto& h : best.value(QStringLiteral("hashes")).toArray()) {
                    if (h.toObject().value(QStringLiteral("algo")).toInt() == 1) {
                        mod.sha1 = h.toObject().value(QStringLiteral("value")).toString();
                    }
                }
                mod.version = best;
            }
            if (--m_pending == 0) {
                loadTitles();
            }
        });
    }
    if (m_pending == 0) {
        loadTitles();
    }
}

void InstanceUpgrade::loadTitles()
{
    QJsonArray modrinth, curse;
    for (const auto& mod : m_mods) {
        if (!mod.projectId.isEmpty() && mod.slug.isEmpty()) {
            if (mod.curse) {
                curse << mod.projectId.toLongLong();
            } else {
                modrinth << mod.projectId;
            }
        }
    }
    m_pending = (modrinth.isEmpty() ? 0 : 1) + (curse.isEmpty() ? 0 : 1);
    if (m_pending == 0) {
        findDependencies();
        return;
    }
    const auto take = [this](bool isCurse, const QJsonArray& projects) {
        QHash<QString, QJsonObject> byId;
        for (const auto& v : projects) {
            const auto o = v.toObject();
            byId.insert(isCurse ? QString::number(qint64(o.value(QStringLiteral("id")).toDouble())) : o.value(QStringLiteral("id")).toString(), o);
        }
        for (auto& mod : m_mods) {
            const auto o = mod.curse == isCurse ? byId.value(mod.projectId) : QJsonObject();
            if (o.isEmpty()) {
                continue;
            }
            mod.title = o.value(isCurse ? QStringLiteral("name") : QStringLiteral("title")).toString(mod.title);
            mod.slug = o.value(QStringLiteral("slug")).toString();
            mod.iconUrl = isCurse ? o.value(QStringLiteral("logo")).toObject().value(QStringLiteral("thumbnailUrl")).toString()
                                  : o.value(QStringLiteral("icon_url")).toString();
        }
        if (--m_pending == 0) {
            findDependencies();
        }
    };
    if (!modrinth.isEmpty()) {
        QUrl url(kModrinth + QStringLiteral("/projects"));
        QUrlQuery q;
        q.addQueryItem(QStringLiteral("ids"), QString::fromUtf8(QJsonDocument(modrinth).toJson(QJsonDocument::Compact)));
        url.setQuery(q);
        request(url.toString(QUrl::FullyEncoded), {}, false,
                [take](const QByteArray& data, const QString&) { take(false, QJsonDocument::fromJson(data).array()); });
    }
    if (!curse.isEmpty()) {
        request(kCurse + QStringLiteral("/mods"), toBody({ { QStringLiteral("modIds"), curse } }), true, [take](const QByteArray& data, const QString&) {
            take(true, QJsonDocument::fromJson(data).object().value(QStringLiteral("data")).toArray());
        });
    }
}

void InstanceUpgrade::findDependencies()
{
    // a new build may need a mod that the old one did not
    QSet<QString> have;
    for (const auto& mod : m_mods) {
        if (!mod.curse) {
            have << mod.projectId;
        }
    }
    QStringList wanted;
    for (const auto& mod : m_mods) {
        if (mod.curse || (mod.state != State::Update && mod.state != State::Added) || !mod.enabled()) {
            continue;
        }
        for (const auto& d : mod.version.value(QStringLiteral("dependencies")).toArray()) {
            const auto o = d.toObject();
            const QString project = o.value(QStringLiteral("project_id")).toString();
            if (o.value(QStringLiteral("dependency_type")).toString() == QLatin1String("required") && !project.isEmpty() && !have.contains(project) &&
                !m_seenDependencies.contains(project)) {
                m_seenDependencies << project;
                wanted << project;
            }
        }
    }
    if (wanted.isEmpty()) {
        finishCheck();
        return;
    }
    m_pending = int(wanted.size());
    for (const QString& project : wanted) {
        QUrl url(kModrinth + QStringLiteral("/project/%1/version").arg(project));
        QUrlQuery q;
        q.addQueryItem(QStringLiteral("loaders"), QString::fromUtf8(QJsonDocument(QJsonArray::fromStringList(loaders())).toJson(QJsonDocument::Compact)));
        q.addQueryItem(QStringLiteral("game_versions"), QStringLiteral("[\"%1\"]").arg(m_minecraft));
        url.setQuery(q);
        request(url.toString(QUrl::FullyEncoded), {}, false, [this](const QByteArray& data, const QString&) {
            const QJsonArray versions = QJsonDocument::fromJson(data).array();
            if (!versions.isEmpty()) {
                Mod mod;
                mod.title = versions.first().toObject().value(QStringLiteral("name")).toString();
                useModrinth(mod, versions.first().toObject());
                if (mod.state == State::Added) {
                    m_mods << mod;
                }
            }
            if (--m_pending == 0) {
                loadTitles();  // names for the new ones, then what those need in turn
            }
        });
    }
}

void InstanceUpgrade::finishCheck()
{
    // what needs a decision first, then what changes, then the rest
    const auto rank = [](State s) {
        switch (s) {
            case State::Missing:
                return 0;
            case State::Unknown:
                return 1;
            case State::Added:
                return 2;
            case State::Update:
                return 3;
            default:
                return 4;
        }
    };
    std::stable_sort(m_mods.begin(), m_mods.end(), [&](const Mod& a, const Mod& b) {
        const int ra = rank(a.state), rb = rank(b.state);
        return ra != rb ? ra < rb : a.title.compare(b.title, Qt::CaseInsensitive) < 0;
    });
    emit checked(m_error);
}

// ---- downloading

void InstanceUpgrade::download(const QString& dir)
{
    cancel();
    m_downloadDir = dir;
    m_error.clear();
    m_done = 0;
    QSet<QString> names;
    for (int i = 0; i < m_mods.size(); ++i) {
        // two jars of the same mod end up as one file, which needs to come only once
        if (!m_mods[i].url.isEmpty() && !names.contains(m_mods[i].newFile)) {
            names << m_mods[i].newFile;
            m_queue << i;
        }
    }
    m_total = int(m_queue.size());
    if (m_queue.isEmpty()) {
        emit downloaded({});
        return;
    }
    QDir().mkpath(dir);
    nextDownload();
}

void InstanceUpgrade::nextDownload()
{
    emit progress(tr("Downloading mods: %1 of %2").arg(m_done).arg(m_total), m_done, m_total);
    if (m_queue.isEmpty() && m_running == 0) {
        emit downloaded({});
        return;
    }
    while (m_running < kParallelDownloads && !m_queue.isEmpty()) {
        ++m_running;
        fetchNow(m_queue.takeFirst());
    }
}

void InstanceUpgrade::fetchNow(int index)
{
    request(m_mods[index].url, {}, false, [this, index](const QByteArray& jar, const QString& error) {
        const Mod& mod = m_mods[index];
        QString problem = error;
        if (problem.isEmpty() && !mod.sha1.isEmpty() &&
            QString::fromLatin1(QCryptographicHash::hash(jar, QCryptographicHash::Sha1).toHex()).compare(mod.sha1, Qt::CaseInsensitive) != 0) {
            problem = tr("the file arrived damaged");
        }
        if (problem.isEmpty()) {
            QFile out(QDir(m_downloadDir).filePath(mod.newFile));
            if (!out.open(QIODevice::WriteOnly) || out.write(jar) != jar.size()) {
                problem = out.errorString();
            }
        }
        if (!problem.isEmpty()) {
            const QString text = tr("Downloading %1 failed: %2. Nothing was changed.").arg(mod.title, problem);
            cancel();
            emit downloaded(text);
            return;
        }
        --m_running;
        ++m_done;
        nextDownload();
    });
}

// ---- swapping the files

QStringList InstanceUpgrade::apply(const QList<Mod>& mods, const QString& modsDir, const QString& downloadDir, const QString& backupDir, bool sameVersion)
{
    QStringList problems;
    const QDir folder(modsDir), fresh(downloadDir);
    QDir().mkpath(modsDir);
    if (!backupDir.isEmpty()) {
        QDir().mkpath(backupDir);
    }
    for (const auto& mod : mods) {
        const bool replaces = mod.state == State::Update || mod.state == State::Added;
        if (replaces) {
            const QString source = fresh.filePath(mod.newFile);
            if (!safeFileName(mod.newFile) || !QFile::exists(source)) {
                problems << tr("%1: the new file is missing").arg(mod.title);
                continue;
            }
            const QString target = folder.filePath(mod.newFile + (mod.enabled() ? QString() : kDisabled));
            // bring the new file in under a temporary name first, so the old one only goes once the new one is really there
            const QString incoming = target + QStringLiteral(".new");
            QFile::remove(incoming);
            if (!QFile::copy(source, incoming)) {
                problems << tr("%1: could not be written").arg(mod.title);
                continue;
            }
            if (!mod.file.isEmpty()) {
                const QString old = folder.filePath(mod.file);
                if (QFile::exists(old)) {
                    const bool gone = backupDir.isEmpty() ? QFile::remove(old) : QFile::rename(old, QDir(backupDir).filePath(mod.file));
                    if (!gone) {
                        QFile::remove(incoming);
                        problems << tr("%1: the old file is in use").arg(mod.title);
                        continue;
                    }
                }
            }
            if (QFile::exists(target)) {
                QFile::remove(target);
            }
            if (!QFile::rename(incoming, target)) {
                problems << tr("%1: could not be written").arg(mod.title);
            }
        } else if (!sameVersion && (mod.state == State::Missing || mod.state == State::Unknown) && mod.enabled() && !mod.keep) {
            const QString off = folder.filePath(mod.file + kDisabled);
            QFile::remove(off);
            if (!QFile::rename(folder.filePath(mod.file), off)) {
                problems << tr("%1: could not be turned off").arg(mod.title);
            }
        }
    }
    return problems;
}

void InstanceUpgrade::writeIndex(const QList<Mod>& mods, const QString& modsDir)
{
    const QDir index(QDir(modsDir).filePath(QStringLiteral(".index")));
    if (!index.exists()) {
        return;  // this instance never had one
    }
    for (const auto& mod : mods) {
        if (mod.state != State::Update && mod.state != State::Added) {
            continue;
        }
        auto version = mod.curse ? FlameMod::loadIndexedPackVersion(mod.version) : Modrinth::loadIndexedPackVersion(mod.version);
        if (!version) {
            continue;
        }
        ModPlatform::IndexedPack pack;
        pack.provider = mod.curse ? ModPlatform::ResourceProvider::FLAME : ModPlatform::ResourceProvider::MODRINTH;
        pack.addonId = mod.curse ? QVariant(mod.projectId.toLongLong()) : QVariant(mod.projectId);
        pack.name = mod.title;
        pack.slug = mod.slug;
        // the entry may be kept under another name (from a modpack, or from the other site): find it by its file
        if (!mod.file.isEmpty()) {
            const QByteArray needle = "'" + baseName(mod.file).toUtf8() + "'";
            const QByteArray needle2 = "\"" + baseName(mod.file).toUtf8() + "\"";
            for (const QFileInfo& f : index.entryInfoList({ QStringLiteral("*.pw.toml") }, QDir::Files)) {
                QFile file(f.absoluteFilePath());
                if (file.open(QIODevice::ReadOnly)) {
                    const QByteArray text = file.readAll();
                    file.close();
                    if (text.contains(needle) || text.contains(needle2)) {
                        // the new entry only knows the side if the old one tells it
                        static const QRegularExpression side(QStringLiteral("^side = ['\"](\\w+)['\"]"), QRegularExpression::MultilineOption);
                        pack.side = ModPlatform::SideType::fromString(side.match(QString::fromUtf8(text)).captured(1));
                        file.remove();
                    }
                }
            }
        }
        auto entry = Metadata::create(index, pack, version.value());
        if (entry.isValid()) {
            Metadata::update(index, entry);
        }
    }
}
