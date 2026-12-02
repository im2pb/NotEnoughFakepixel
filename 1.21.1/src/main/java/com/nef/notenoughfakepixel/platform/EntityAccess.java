package com.nef.notenoughfakepixel.platform;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.Collection;
import java.util.UUID;

public final class EntityAccess {
    private EntityAccess() {}

    public static Vec3d position(Entity entity) {
        return entity.getPos();
    }

    public static World world(Entity entity) {
        return entity.getWorld();
    }

    public static String profileName(GameProfile profile) {
        return profile.getName();
    }

    public static Collection<Property> textures(GameProfile profile) {
        return profile.getProperties().get("textures");
    }

    public static Collection<Property> textures(ProfileComponent profile) {
        return profile.properties().get("textures");
    }

    public static ProfileComponent skullProfile(UUID id, String texture) {
        var profile = new GameProfile(id, "NEFContact");
        profile.getProperties().put("textures", new Property("textures", texture));
        return new ProfileComponent(profile);
    }

    public static UUID profileId(GameProfile profile) {
        return profile.getId();
    }

    public static UUID profileId(ProfileComponent profile) {
        return profile.id().orElse(null);
    }
}
