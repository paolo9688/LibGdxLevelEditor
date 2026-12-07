package com.github.paolo9688.libgdxleveleditor.render;

import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.Array;
import com.github.paolo9688.libgdxleveleditor.model.AssetCatalog;
import com.github.paolo9688.libgdxleveleditor.model.LevelData;

import java.util.Comparator;

/**
 * Renderer 2D standalone per disegnare layer dinamici tile (con frustum culling) e prop con Y-Sorting.
 */
public class LevelRenderer {
    private final AssetCatalog catalog;
    private final Array<LevelData.PropPlacement> sortedProps = new Array<>();
    private final Comparator<LevelData.PropPlacement> propYComparator = (a, b) -> {
        float ya = getPropSortY(a);
        float yb = getPropSortY(b);
        return Float.compare(yb, ya);
    };

    public LevelRenderer(AssetCatalog catalog) {
        this.catalog = catalog;
    }

    public float getPropSortY(LevelData.PropPlacement prop) {
        AssetCatalog.PropDef def = catalog.getProp(prop.type);
        return prop.y + (def != null ? def.sortYOffset : 0f);
    }

    /**
     * Renderizza un singolo Tile Layer dinamico con frustum culling rispetto alla camera.
     */
    public void renderTileLayer(SpriteBatch batch, LevelData data, LevelData.MapLayer layer, OrthographicCamera camera) {
        if (data == null || layer == null || layer.type != LevelData.LayerType.TILE || layer.tiles == null) return;

        int ts = data.tileSize;
        float halfW = (camera.viewportWidth * camera.zoom) / 2f;
        float halfH = (camera.viewportHeight * camera.zoom) / 2f;

        int startX = Math.max(0, (int) Math.floor((camera.position.x - halfW) / ts) - 1);
        int endX = Math.min(data.width - 1, (int) Math.ceil((camera.position.x + halfW) / ts) + 1);
        int startY = Math.max(0, (int) Math.floor((camera.position.y - halfH) / ts) - 1);
        int endY = Math.min(data.height - 1, (int) Math.ceil((camera.position.y + halfH) / ts) + 1);

        for (int y = startY; y <= endY; y++) {
            int rowOffset = y * data.width;
            float py = y * ts;
            for (int x = startX; x <= endX; x++) {
                String tileId = layer.tiles[rowOffset + x];
                if (tileId == null) continue;
                AssetCatalog.TileDef def = catalog.getTile(tileId);
                if (def != null) {
                    batch.draw(def.region, x * ts, py, ts, ts);
                }
            }
        }
    }

    /**
     * Renderizza un singolo Prop Layer dinamico ordinando i prop per Y (top-down Y-Sorting).
     */
    public void renderPropLayerSorted(SpriteBatch batch, LevelData.MapLayer layer) {
        if (layer == null || layer.type != LevelData.LayerType.PROP || layer.props == null || layer.props.size == 0) return;

        sortedProps.clear();
        sortedProps.addAll(layer.props);
        sortedProps.sort(propYComparator);

        for (int i = 0; i < sortedProps.size; i++) {
            LevelData.PropPlacement prop = sortedProps.get(i);
            AssetCatalog.PropDef def = catalog.getProp(prop.type);
            if (def != null) {
                batch.draw(def.region, prop.x, prop.y, def.width, def.height);
            }
        }
    }

    /**
     * Renderizza tutti i layer visibili di tipo TILE e PROP nell'ordine definito in {@link LevelData#layers}.
     */
    public void renderAllVisibleLayers(SpriteBatch batch, LevelData data, OrthographicCamera camera) {
        if (data == null || data.layers == null) return;
        for (int i = 0; i < data.layers.size; i++) {
            LevelData.MapLayer layer = data.layers.get(i);
            if (!layer.visible) continue;
            if (layer.type == LevelData.LayerType.TILE) {
                renderTileLayer(batch, data, layer, camera);
            } else if (layer.type == LevelData.LayerType.PROP) {
                renderPropLayerSorted(batch, layer);
            }
        }
    }
}
