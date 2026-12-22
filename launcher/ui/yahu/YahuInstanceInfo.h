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

#include <QString>

class BaseInstance;

// The few facts about an instance that the library and the banner show. Read straight from its component file, so it is cheap
// enough for a whole library, and kept until that file changes.
struct YahuInstanceInfo {
    QString minecraft;  // "26.3"
    QString loader;     // "Fabric", or empty for plain Minecraft

    // "26.3 · Fabric"
    QString line() const;

    static YahuInstanceInfo of(const BaseInstance* instance);
    // How many mods are turned on. Looks into the folder, so ask when something changed, not on every frame.
    static int countMods(const BaseInstance* instance);
};
