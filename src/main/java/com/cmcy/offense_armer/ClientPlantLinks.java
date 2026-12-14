package com.cmcy.offense_armer;

import java.util.List;

/** 只同步当前菜单可见的一页。 */
record ClientPlantLinks(int page, int total, List<ModNetwork.PlantLink> links) {
    static final int ROWS = 4;
    static final ClientPlantLinks EMPTY = new ClientPlantLinks(0, 0, List.of());

    int lastPage() {
        return Math.max(0, total - 1) / ROWS;
    }
}
