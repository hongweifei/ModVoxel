package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;

/**
 * 实体和玩家奇偶 ID 的映射规则，包括动作系列标准化和专用玩家动作提示。实体听起来决心 {@code modvoxel:entity/<subject>/<family>}。
 */
final class EntitySoundMapper {

    private EntitySoundMapper() {
    }

    static SoundMapping mapEntity(String[] parts, long hash) {
        String subject = parts.length > 1 ? parts[1] : "generic";
        String actionTokens = parts.length > 2 ? SoundMapperTokens.join(parts, 2) : "ambient";
        if (subject.equals("player")) {
            return mapPlayerAction(actionTokens);
        }
        if (subject.equals("lightning_bolt")) {
            if (actionTokens.contains("thunder")) {
                return new SoundMapping(SoundIds.WEATHER_THUNDER, SoundCategory.WEATHER, 0.95f, 1.0f, 48.0f, false);
            }
            return new SoundMapping(SoundIds.WEATHER_LIGHTNING, SoundCategory.WEATHER, 0.9f, 1.0f, 48.0f, false);
        }
        if (subject.contains("arrow") && actionTokens.contains("hit")) {
            return new SoundMapping(SoundIds.COMBAT_ARROW_HIT, SoundCategory.ENTITY, 0.65f, 1.0f, 16.0f, false);
        }
        if (subject.contains("arrow") && actionTokens.contains("shoot")) {
            return new SoundMapping(SoundIds.COMBAT_ARROW_SHOOT, SoundCategory.ENTITY, 0.65f, 1.0f, 16.0f, false);
        }
        String family = entityFamily(actionTokens);
        float volume = switch (family) {
            case "death" -> 0.85f;
            case "hurt" -> 0.75f;
            case "attack" -> 0.8f;
            case "step", "jump" -> 0.42f;
            case "eat", "drink" -> 0.55f;
            case "swim", "splash" -> 0.5f;
            case "equip", "use" -> 0.6f;
            case "explode" -> 0.95f;
            default -> 0.55f;
        };
        float range = family.equals("explode") ? 24.0f : 16.0f;
        ResourceLocation sound = SoundIds.entity(SoundMapperTokens.sanitize(subject), family);
        return new SoundMapping(sound, SoundCategory.ENTITY, volume, 1.0f, range, false);
    }

    static SoundMapping mapPlayerAction(String rawAction) {
        String tokens = rawAction.replace('/', '.');
        if (tokens.contains("death")) {
            return player(SoundIds.PLAYER_DEATH, 0.9f);
        }
        if (tokens.contains("drown")) {
            return player(SoundIds.PLAYER_HURT_DROWN, 0.8f);
        }
        if (tokens.contains("freeze")) {
            return player(SoundIds.PLAYER_HURT_FREEZE, 0.8f);
        }
        if (tokens.contains("on_fire") || tokens.contains("burn")) {
            return player(SoundIds.PLAYER_HURT_FIRE, 0.8f);
        }
        if (tokens.contains("berry")) {
            return player(SoundIds.PLAYER_HURT_BERRY, 0.7f);
        }
        if (tokens.contains("hurt")) {
            return player(SoundIds.PLAYER_HURT, 0.85f);
        }
        if (tokens.contains("attack.crit")) {
            return player(SoundIds.PLAYER_ATTACK_CRIT, 0.8f);
        }
        if (tokens.contains("attack.sweep")) {
            return player(SoundIds.PLAYER_ATTACK_SWEEP, 0.75f);
        }
        if (tokens.contains("attack.strong")) {
            return player(SoundIds.PLAYER_ATTACK_STRONG, 0.8f);
        }
        if (tokens.contains("attack.knockback")) {
            return player(SoundIds.PLAYER_ATTACK_KNOCKBACK, 0.75f);
        }
        if (tokens.contains("attack")) {
            return player(SoundIds.PLAYER_ATTACK_WEAK, 0.7f);
        }
        if (tokens.contains("big_fall")) {
            return player(SoundIds.PLAYER_FALL_BIG, 0.8f);
        }
        if (tokens.contains("small_fall")) {
            return player(SoundIds.PLAYER_FALL_SMALL, 0.6f);
        }
        if (tokens.contains("splash.high")) {
            return player(SoundIds.PLAYER_SPLASH_HIGH, 0.8f);
        }
        if (tokens.contains("splash")) {
            return player(SoundIds.PLAYER_SPLASH, 0.75f);
        }
        if (tokens.contains("swim")) {
            return player(SoundIds.PLAYER_SWIM, 0.55f);
        }
        if (tokens.contains("breath")) {
            return player(SoundIds.PLAYER_BREATH, 0.55f);
        }
        if (tokens.contains("burp")) {
            return player(SoundIds.PLAYER_BURP, 0.65f);
        }
        if (tokens.contains("levelup")) {
            return player(SoundIds.PLAYER_LEVELUP, 0.8f);
        }
        if (tokens.contains("teleport")) {
            return player(SoundIds.PLAYER_TELEPORT, 0.75f);
        }
        if (tokens.contains("eat")) {
            return player(SoundIds.PLAYER_EAT, 0.65f);
        }
        if (tokens.contains("drink")) {
            return player(SoundIds.PLAYER_DRINK, 0.65f);
        }
        return player(SoundIds.PLAYER_STEP, 0.45f);
    }

    private static SoundMapping player(ResourceLocation sound, float volume) {
        return new SoundMapping(sound, SoundCategory.PLAYER, volume, 1.0f, 16.0f, false);
    }

    private static String entityFamily(String tokens) {
        if (tokens.contains("death")) {
            return "death";
        }
        if (tokens.contains("hurt") || tokens.contains("damage")) {
            return "hurt";
        }
        if (tokens.contains("explode") || tokens.contains("explosion") || tokens.contains("primed")
                || tokens.contains("fuse")) {
            return "explode";
        }
        if (tokens.contains("eat") || tokens.contains("milk") || tokens.contains("beg_for_food")) {
            return tokens.contains("milk") ? "drink" : "eat";
        }
        if (tokens.contains("drink") || tokens.contains("potion")) {
            return "drink";
        }
        if (tokens.contains("swim") || tokens.contains("squirt")) {
            return "swim";
        }
        if (tokens.contains("splash") || tokens.contains("flop") || tokens.contains("dash")) {
            return "splash";
        }
        if (tokens.contains("step") || tokens.contains("gallop") || tokens.contains("shamble")) {
            return "step";
        }
        if (tokens.contains("jump") || tokens.contains("land") || tokens.contains("fall")
                || tokens.contains("roll") || tokens.contains("unroll") || tokens.contains("flap")) {
            return "jump";
        }
        if (tokens.contains("equip") || tokens.contains("saddle") || tokens.contains("swag")
                || tokens.contains("harness") || tokens.contains("shear") || tokens.contains("armor")
                || tokens.contains("horn_break")) {
            return "equip";
        }
        if (tokens.contains("attack") || tokens.contains("bite") || tokens.contains("sting")
                || tokens.contains("ram") || tokens.contains("impact") || tokens.contains("hit")
                || tokens.contains("smash") || tokens.contains("lunge") || tokens.contains("sonic")
                || tokens.contains("shoot") || tokens.contains("throw") || tokens.contains("spit")
                || tokens.contains("cast") || tokens.contains("charge") || tokens.contains("roar")
                || tokens.contains("scream") || tokens.contains("howl") || tokens.contains("growl")
                || tokens.contains("angry") || tokens.contains("hiss")
                || tokens.contains("stunned") || tokens.contains("retreat") || tokens.contains("warning")) {
            return "attack";
        }
        if (tokens.contains("open") || tokens.contains("close") || tokens.contains("break")
                || tokens.contains("place") || tokens.contains("add_item") || tokens.contains("remove_item")
                || tokens.contains("rotate_item") || tokens.contains("chest") || tokens.contains("use")) {
            return "use";
        }
        return "ambient";
    }
}
