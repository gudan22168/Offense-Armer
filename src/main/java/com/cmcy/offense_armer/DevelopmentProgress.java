package com.cmcy.offense_armer;

import java.util.EnumMap;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** 角色进度随能力存档。训练计时器和飞行里程只在本次会话有效。 */
final class DevelopmentProgress {
    enum Skill {
        GUARD(1, 4, 1), INTERCEPT(2, 6, 2), CUSHION(3, 5, 4), FLIGHT(4, 4, 8);

        final int level;
        final int points;
        final int flag;

        static Skill current(int level) {
            for (var skill : values()) if (skill.level==level) return skill;
            return null;
        }

        Skill(int level, int points, int flag) {
            this.level = level;
            this.points = points;
            this.flag = flag;
        }
    }

    static final int MAX = 100;
    static final int DARK_MAY = 1;
    static final Codec<DevelopmentProgress> CODEC = RecordCodecBuilder.create(b -> b.group(
            Codec.INT.optionalFieldOf("mastery", 0).forGetter(p -> p.mastery),
            Codec.INT.optionalFieldOf("skills", 0).forGetter(p -> p.skills),
            Codec.INT.optionalFieldOf("archives", 0).forGetter(p -> p.archives)
    ).apply(b, DevelopmentProgress::new));

    private int mastery;
    private int skills;
    private int archives;
    private final EnumMap<Skill, Long> lastUse = new EnumMap<>(Skill.class);
    private final EnumMap<Skill, UUID> lastSource = new EnumMap<>(Skill.class);
    private Skill previous;
    private double distance;

    DevelopmentProgress() {
        this(0, 0, 0);
    }

    private DevelopmentProgress(int mastery, int skills, int archives) {
        this.mastery = Math.clamp(mastery, 0, MAX);
        this.skills = skills & 15;
        this.archives = archives & DARK_MAY;
    }

    int mastery() { return mastery; }
    int skills() { return skills; }
    int flightBlocks() { return (int)distance; }
    int archives() { return archives; }

    void readArchive(int card) {
        archives |= card & DARK_MAY;
    }

    void resetStage() {
        mastery = skills = 0;
        distance = 0;
        previous = null;
        lastUse.clear();
        lastSource.clear();
    }

    boolean travel(double blocks) {
        if (!(blocks > 0 && blocks <= 16)) return false;
        distance += blocks;
        if (distance < 48) return false;
        distance -= 48;
        return true;
    }

    int practice(Skill skill, long now, UUID source) {
        if (mastery == MAX) return 0;
        long elapsed = now - lastUse.getOrDefault(skill, now - 600);
        if (elapsed >= 0 && elapsed < 600) {
            if (elapsed < 80 || (source != null && source.equals(lastSource.get(skill)))) return 0;
        }
        int gain = skill.points;
        if ((skills & skill.flag) == 0) {
            gain += 5;
        } else if (previous == skill && elapsed >= 0 && elapsed < 400) {
            gain /= 2;
        }
        lastUse.put(skill, now);
        if (source != null) lastSource.put(skill, source);
        previous = skill;
        skills |= skill.flag;
        gain = Math.min(gain, MAX - mastery);
        mastery += gain;
        return gain;
    }
}
