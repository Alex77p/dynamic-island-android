// Implemented by the Dynamic Island app; handed to a module in attach().
// New methods are only ever added at the END, so older modules and hosts keep working.
package com.ajit.dynamicisland.sdk;

import android.os.Bundle;

interface IIslandHost {
    int apiVersion();
    /** Show or update a card. See IslandContract for the keys. */
    oneway void postCard(in Bundle card);
    oneway void removeCard(String cardId);
    /** API 2: show or update this module's tile on the app's Island tab (one per module). */
    oneway void postTile(in Bundle tile);
    oneway void removeTile();
    /** API 3: replace this module's validated declarative Edge Bar entries. */
    oneway void setEdgeBar(in Bundle payload);
    /** API 3: remove this module's Edge Bar contribution. */
    oneway void clearEdgeBar();
    /** API 4: independently paged custom Edge Bar tiles. */
    oneway void setEdgeBarTiles(in Bundle page);
}
