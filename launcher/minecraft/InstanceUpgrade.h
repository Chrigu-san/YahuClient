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
#pragma once

#include <QHash>
#include <QJsonObject>
#include <QList>
#include <QObject>
#include <QSet>
#include <QString>
#include <QStringList>

#include <functional>

class QNetworkReply;

// Moving an instance's mods to another Minecraft version (or just to their newest build). check() finds out what every jar is
// by its hash, on Modrinth first and CurseForge for the rest, and which build fits; download() fetches those builds into a
// folder of their own; apply() then swaps the files. Nothing in the instance changes before apply(), so a lost connection
// never leaves half an update behind.
class InstanceUpgrade : public QObject {
    Q_OBJECT
   public:
    enum class State {
        Update,   // a newer or fitting build was found
        Fits,     // the installed build is already the right one
        Added,    // not installed yet, but an updated mod needs it
        Missing,  // known, but there is no build for that Minecraft version
        Unknown   // on neither site
    };
    struct Mod {
        QString file;  // the installed file, "x.jar" or "x.jar.disabled"; empty for Added
        QString title;
        QString iconUrl;
        State state = State::Unknown;
        QString oldVersion;
        QString newVersion;
        QString newFile;
        QString url;
        QString sha1;       // of the new file, if the site tells it
        bool keep = false;  // Missing and Unknown: leave it on although nobody says that it fits

        bool enabled() const { return !file.endsWith(QStringLiteral(".disabled")); }

        // for the launcher's own mod index
        bool curse = false;
        QString projectId;
        QString slug;
        QJsonObject version;
    };

    explicit InstanceUpgrade(QObject* parent = nullptr);

    // Looks at every mod in the folder; emits checked() when the list is ready. `sameVersion`: the instance stays on its
    // Minecraft version, so mods without an update simply stay as they are. Calling it again drops the earlier check.
    void check(const QString& modsDir, const QString& minecraft, const QString& loader, bool sameVersion);
    // Fetches all new files into `dir`; emits downloaded().
    void download(const QString& dir);
    void cancel();

    const QList<Mod>& mods() const { return m_mods; }
    void setKeep(int index, bool keep);
    int count(State state) const;
    // How many mods get turned off by apply().
    int turnedOff() const;

    // Puts the downloaded files into the mods folder: a disabled mod stays disabled, replaced jars move to `backupDir` (or are
    // deleted if that is empty), and mods that don't fit get turned off unless kept. Returns what went wrong, empty if nothing.
    static QStringList apply(const QList<Mod>& mods, const QString& modsDir, const QString& downloadDir, const QString& backupDir,
                             bool sameVersion);
    // Brings the launcher's mod index (mods/.index) in line with the new files.
    static void writeIndex(const QList<Mod>& mods, const QString& modsDir);

    // A plain jar name that can't leave the folder it is written to.
    static bool safeFileName(const QString& name);

   signals:
    void progress(const QString& text, int done, int total);
    void checked(const QString& error);
    void downloaded(const QString& error);

   private:
    using Answer = std::function<void(const QByteArray& data, const QString& error)>;
    void request(const QString& url, const QByteArray& body, bool curse, Answer answer);

    void identify();
    void findUpdates();
    void findOnCurseForge();
    void findCurseFiles();
    void loadTitles();
    void findDependencies();
    void finishCheck();
    void useModrinth(Mod& mod, const QJsonObject& version);
    void nextDownload();
    void fetchNow(int index);
    QStringList loaders() const;

    QList<Mod> m_mods;
    QHash<QString, QString> m_sha1;    // installed file -> hash; kept between checks, hashing is the slow part
    QHash<QString, QString> m_murmur;  // installed file -> CurseForge's fingerprint
    QHash<QString, QJsonObject> m_current;  // installed file -> the Modrinth version it is
    QString m_modsDir, m_minecraft, m_loader, m_downloadDir;
    bool m_sameVersion = false;
    int m_generation = 0;  // answers to an earlier check are ignored
    int m_pending = 0;
    QString m_error;
    QSet<QString> m_seenDependencies;

    QList<int> m_queue;
    int m_running = 0, m_done = 0, m_total = 0;
    QList<QNetworkReply*> m_replies;
};
