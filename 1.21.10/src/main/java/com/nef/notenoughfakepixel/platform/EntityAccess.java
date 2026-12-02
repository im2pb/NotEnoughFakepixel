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
        return entity.getEntityPos();
    }

    public static World world(Entity entity) {
        return entity.getEntityWorld();
    }

    public static String profileName(GameProfile profile) {
        return profile.name();
    }

    public static Collection<Property> textures(GameProfile profile) {
        return profile.properties().get("textures");
    }

    public static Collection<Property> textures(ProfileComponent profile) {
        return textures(profile.getGameProfile());
    }

    public static ProfileComponent skullProfile(UUID id, String texture) {
        var properties = new com.mojang.authlib.properties.PropertyMap(
                com.google.common.collect.ImmutableMultimap.of("textures", new Property("textures", texture)));
        return ProfileComponent.ofStatic(new GameProfile(id, "NEFContact", properties));
    }

    public static UUID profileId(GameProfile profile) {
        return profile.id();
    }

    public static UUID profileId(ProfileComponent profile) {
        return profile.getGameProfile().id();
    }
}
