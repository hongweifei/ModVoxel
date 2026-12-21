package dev.modvoxel.client.audio.synth;

import dev.modvoxel.client.audio.data.MaterialData;

import java.util.List;
import java.util.Locale;

/**
 * 关键字/属性分类器将方块 id 映射到 {@link MaterialKind}。规则顺序与关键词来自
 * {@code modvoxel:audio/synth/materials.json}；此处只保留匹配与回退算法。
 */
final class MaterialClassifier {

    private MaterialClassifier() {
    }

    static MaterialKind classify(String path, boolean liquid) {
        MaterialData data = MaterialData.get();
        if (path == null) {
            return liquid ? data.defaultLiquid() : data.defaultSolid();
        }
        String lower = path.toLowerCase(Locale.ROOT);
        for (MaterialData.ClassifierRule rule : data.classifierRules()) {
            if (rule instanceof MaterialData.ContainsAnyRule keywordRule) {
                if (matches(lower, keywordRule.keywords())) {
                    return keywordRule.result();
                }
            } else if (rule instanceof MaterialData.BambooRule bambooRule) {
                if (lower.contains(bambooRule.keyword())) {
                    return lower.contains(bambooRule.saplingKeyword())
                            ? bambooRule.saplingResult() : bambooRule.result();
                }
            } else if (rule instanceof MaterialData.WoodSpeciesRule speciesRule) {
                if (matches(lower, speciesRule.contextKeywords())) {
                    for (MaterialData.SpeciesRule species : speciesRule.species()) {
                        if (matches(lower, species.matchAny())) {
                            return species.result();
                        }
                    }
                    return speciesRule.result();
                }
            } else if (rule instanceof MaterialData.ContainsAnyOrLiquidRule liquidRule) {
                if (liquid || matches(lower, liquidRule.keywords())) {
                    return liquidRule.result();
                }
            } else if (rule instanceof MaterialData.FallbackRule) {
                return liquid ? data.defaultLiquid() : data.defaultSolid();
            }
        }
        return liquid ? data.defaultLiquid() : data.defaultSolid();
    }

    private static boolean matches(String path, List<String> keywords) {
        for (String keyword : keywords) {
            if (path.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
