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
#include <QList>
#include <QPixmap>
#include <QSet>
#include <QWidget>

class QLabel;
class QLineEdit;
class QNetworkReply;
class QTimer;
class QVBoxLayout;

// Picking mods while making an instance, right on the same page: one search box, one list, one click to add. Results come
// from Modrinth and CurseForge together (where a mod comes from is not shown), always only mods that have a build for the
// chosen Minecraft version and mod loader. download() then fetches the picks, everything they require, and (for Fabric and
// Quilt) Fabric API, into a folder.
class YahuModPicker : public QWidget {
    Q_OBJECT
   public:
    struct Mod {
        QString source;  // "modrinth" or "curseforge"
        QString id;      // project id (Modrinth) or mod id (CurseForge)
        QString slug;
        QString title;
        QString summary;
        QString iconUrl;
        qint64 downloads = 0;
    };

    explicit YahuModPicker(QWidget* parent = nullptr);

    // The Minecraft version and mod loader ("fabric", "quilt", "forge", "neoforge"; empty: none) the mods must fit.
    void setTarget(const QString& version, const QString& loader);
    QList<Mod> picks() const { return m_picks; }

    // Downloads the picks and their required mods (plus Fabric API) for the current version into `dir`, one after the other.
    // Emits progress() along the way and finished() at the end, with an error text (empty when all went well).
    void download(const QString& dir, bool withFabricApi);
    void cancel();

   signals:
    void picksChanged();
    void progress(const QString& text);
    void finished(const QString& error);

   private:
    void search();
    void searchFinished();
    void rebuild();
    void togglePick(const Mod& mod);
    void refreshPicksLabel();
    void loadIcon(const QString& url, QLabel* target);
    QNetworkReply* get(const QString& url, bool curseforge = false);

    // downloading
    struct Job {
        QString source, id;
        QString title;
    };
    void next();
    void fail(const QString& text);

    QLineEdit* m_search = nullptr;
    QLabel* m_info = nullptr;
    QLabel* m_picked = nullptr;
    QWidget* m_list = nullptr;
    QVBoxLayout* m_rows = nullptr;
    QTimer* m_debounce = nullptr;

    QString m_version;
    QString m_loader;
    int m_generation = 0;
    int m_pending = 0;
    QList<Mod> m_modrinth, m_curse, m_results, m_picks;
    QHash<QString, QPixmap> m_icons;

    QString m_dir;
    QList<Job> m_queue;
    QSet<QString> m_seen;  // "source:id" and "slug:<slug>" of what is in or done, so nothing comes twice
    QStringList m_missing;
    int m_done = 0;
    bool m_running = false;
    QNetworkReply* m_reply = nullptr;
};
