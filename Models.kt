package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

const val ADMIN_EMAIL = "deepanshudev1509@gmail.com"
const val OWNER_PUBLIC_ID = "OWNER"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class RoomCategory(val label: String) {
    MUSIC_CHAT("Music & Chat"),
    PARTY_GAMES("Party Games"),
    TALK("Talk");

    companion object {
        fun fromRaw(raw: String?): RoomCategory =
            entries.firstOrNull { it.label == raw || it.name == raw } ?: MUSIC_CHAT
    }
}

enum class AvatarFrame(
    val id: String,
    val label: String,
    val badgeEmoji: String,
    val ownerOnly: Boolean = false
) {
    NONE("none", "No Frame", "", false),
    HOSTING_FRAME("hosting_frame", "Host Frame", "\uD83D\uDC51", ownerOnly = true),
    FRAME_130209("frame_130209", "Frame 130209", "\uD83D\uDC9C", ownerOnly = true),
    GORILLA_FRAME("gorilla_frame", "Gorilla Admin", "\uD83E\uDD8D", ownerOnly = true),
    ROSE_WING_FRAME("rose_wing_frame", "Grand Rose Wing", "\uD83C\uDF39", ownerOnly = true),
    SAWAN_FRAME("sawan_frame", "Sawan Royal", "\uD83E\uDD81", ownerOnly = true),
    AGENCY_FRAME("agency_frame", "Agency Wings", "\uD83C\uDFE2", false),
    BD_FRAME("bd_frame", "BD Wings", "\uD83D\uDCBC", false),
    BD_LEADER_FRAME("bd_leader_frame", "BD Leader Gold", "\uD83C\uDFC6", false),
    ADMIN_FRAME("admin_frame", "Admin Crimson", "\uD83D\uDEE1\uFE0F", false),
    SUPER_ADMIN_FRAME("super_admin_frame", "Super Admin Nova", "\u26A1", false),
    OWNER_FRAME("owner_frame", "Owner Crown", "\uD83D\uDC51", false);

    companion object {
        fun fromRaw(raw: String?): AvatarFrame =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: NONE

        fun unlockableFrames(): List<AvatarFrame> =
            entries.filter { it != NONE }

        fun unlockableFrameIds(): List<String> =
            unlockableFrames().map { it.id }

        fun grantableFrames(callerIsOwner: Boolean): List<AvatarFrame> =
            entries.filter { it != NONE && (callerIsOwner || !it.ownerOnly) }

        fun grantableFrameIds(callerIsOwner: Boolean): List<String> =
            grantableFrames(callerIsOwner).map { it.id }
    }
}

enum class EntryEffect(
    val id: String,
    val label: String,
    val badgeEmoji: String,
    val isPremium: Boolean
) {
    SPARKLE_STEP("sparkle_step", "Sparkle Step", "\u2728", false),
    NEON_WAVE("neon_wave", "Neon Wave", "\uD83C\uDF0A", false),
    STARLIGHT_GLIDE("starlight_glide", "Starlight Glide", "\uD83C\uDF20", false),
    SAKURA_BREEZE("sakura_breeze", "Sakura Breeze", "\uD83C\uDF38", false),
    THUNDER_STEP("thunder_step", "Thunder Step", "\u26A1", false),
    GOLDEN_CARPET("golden_carpet", "Golden Carpet", "\uD83C\uDF1F", true),
    ROYAL_LION_ENTRY("royal_lion_entry", "Royal Lion Ride", "\uD83E\uDD81", true),
    DRAGON_ARRIVAL("dragon_arrival", "Fire Dragon Ride", "\uD83D\uDC09", true),
    SUPERCAR_ENTRY("supercar_entry", "Galaxy Supercar", "\uD83C\uDFCE\uFE0F", true),
    OWNER_IMPERIAL("owner_imperial", "Owner Imperial", "\uD83D\uDC51", true);

    companion object {
        fun starterEntries(): List<EntryEffect> =
            entries.filter { !it.isPremium }

        fun starterEntryForUid(uid: String): EntryEffect {
            val pool = starterEntries()
            if (uid.isBlank()) return SPARKLE_STEP
            val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
            val index = ((digest[0].toInt() and 0x7F) % pool.size)
            return pool[index]
        }

        fun allEntryIds(): List<String> =
            entries.map { it.id }

        fun fromRaw(raw: String?): EntryEffect? =
            entries.firstOrNull { it.id == raw || it.name == raw }

        fun fromRawOrDefault(raw: String?, uid: String): EntryEffect =
            fromRaw(raw) ?: starterEntryForUid(uid)
    }
}

enum class UserRole(
    val id: String,
    val label: String,
    val badgeEmoji: String,
    val defaultFrame: AvatarFrame
) {
    USER("user", "Member", "", AvatarFrame.NONE),
    HOSTING("hosting", "Hosting", "\uD83C\uDF99\uFE0F", AvatarFrame.HOSTING_FRAME),
    AGENCY("agency", "Agency", "\uD83C\uDFE2", AvatarFrame.AGENCY_FRAME),
    BD("bd", "BD", "\uD83D\uDCBC", AvatarFrame.BD_FRAME),
    BD_LEADER("bd_leader", "BD Leader", "\uD83C\uDFC6", AvatarFrame.BD_LEADER_FRAME),
    ADMIN("admin", "Admin", "\uD83D\uDEE1\uFE0F", AvatarFrame.ADMIN_FRAME),
    SUPER_ADMIN("super_admin", "Super Admin", "\u26A1", AvatarFrame.SUPER_ADMIN_FRAME),
    OWNER("owner", "Owner", "\uD83D\uDC51", AvatarFrame.OWNER_FRAME);

    fun canAccessAdminCenter(): Boolean =
        this == ADMIN || this == SUPER_ADMIN || this == OWNER

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.id == raw || it.name == raw || it.label == raw } ?: USER

        fun assignableRoles(callerIsOwnerOrSuperAdmin: Boolean): List<UserRole> =
            if (callerIsOwnerOrSuperAdmin) {
                listOf(USER, HOSTING, AGENCY, BD, BD_LEADER, ADMIN, SUPER_ADMIN)
            } else {
                listOf(USER, HOSTING, AGENCY, BD, BD_LEADER)
            }
    }
}

fun generateNumericPublicId(uid: String): String {
    if (uid.isBlank()) return "100001"
    val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
    val raw = ((digest[0].toInt() and 0x7F) shl 24) or
        ((digest[1].toInt() and 0xFF) shl 16) or
        ((digest[2].toInt() and 0xFF) shl 8) or
        (digest[3].toInt() and 0xFF)
    val sixDigit = 100000 + (raw % 900000)
    return sixDigit.toString()
}

enum class UniqueIdType(val id: String, val label: String, val hint: String) {
    BINARY("binary", "Binary ID (0 & 1)", "e.g. 10101010"),
    ALPHABETIC("alphabetic", "Alphabetic ID (A-Z)", "e.g. DEEPANSHU");

    companion object {
        fun fromRaw(raw: String?): UniqueIdType =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: BINARY
    }
}

object UniqueIdValidator {
    private val binaryRegex = Regex("^[01]{2,20}$")
    private val alphaRegex = Regex("^[A-Z]{2,20}$")

    fun normalize(raw: String, type: UniqueIdType): String {
        val trimmed = raw.trim()
        return if (type == UniqueIdType.ALPHABETIC) trimmed.uppercase() else trimmed
    }

    fun isValid(raw: String, type: UniqueIdType): Boolean {
        val norm = normalize(raw, type)
        return when (type) {
            UniqueIdType.BINARY -> binaryRegex.matches(norm)
            UniqueIdType.ALPHABETIC -> alphaRegex.matches(norm)
        }
    }

    fun validationMessage(raw: String, type: UniqueIdType): String? {
        val norm = normalize(raw, type)
        if (norm.isBlank()) return "Enter a Unique ID"
        return when (type) {
            UniqueIdType.BINARY ->
                if (!binaryRegex.matches(norm)) "Binary ID must contain only 0 and 1 (2 to 20 digits)" else null
            UniqueIdType.ALPHABETIC ->
                if (!alphaRegex.matches(norm)) "Alphabetic ID must contain only A-Z letters (2 to 20 chars, no numbers or symbols)" else null
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CustomFrameAsset(
    @DocumentId val id: String = "",
    val mimeType: String = "image/png",
    val sourceFormat: String = "PNG",
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val chunkCount: Int = 0,
    val inlineBase64: String = "",
    val enabled: Boolean = true,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class CustomGiftAsset(
    @DocumentId val id: String = "",
    val name: String = "",
    val coinPrice: Long = 100L,
    val emoji: String = "\uD83C\uDF81",
    val mimeType: String = "image/png",
    val sourceFormat: String = "PNG",
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val chunkCount: Int = 0,
    val inlineBase64: String = "",
    val enabled: Boolean = true,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    fun toGiftItem(): GiftItem = GiftItem(
        id = "custom_gift_$id",
        name = name.ifBlank { "Custom Gift" },
        emoji = emoji.ifBlank { "\uD83C\uDF81" },
        coins = coinPrice.coerceAtLeast(1L),
        isLuxury = coinPrice >= 150L,
        customAssetId = id
    )
}

@Keep
@IgnoreExtraProperties
data class CustomEntryAsset(
    @DocumentId val id: String = "",
    val name: String = "",
    val mimeType: String = "image/gif",
    val sourceFormat: String = "GIF",
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val chunkCount: Int = 0,
    val inlineBase64: String = "",
    val enabled: Boolean = true,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class UniqueIdRecord(
    @DocumentId val id: String = "",
    val uniqueId: String = "",
    val idType: String = UniqueIdType.BINARY.id,
    val assignedUid: String = "",
    val assignedName: String = "",
    val updatedAtMs: Long = 0L
) {
    fun typeEnum(): UniqueIdType = UniqueIdType.fromRaw(idType)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val publicId: String = "",
    val displayName: String = "Aarav",
    val email: String = "",
    val coins: Long = 500L,
    val vipEnabled: Boolean = true,
    val role: String = UserRole.USER.id,
    val activeFrame: String = AvatarFrame.NONE.id,
    val activeCustomFrameId: String = "",
    val unlockedFrames: List<String> = emptyList(),
    val unlockedCustomFrames: List<String> = emptyList(),
    val activeEntry: String = EntryEffect.SPARKLE_STEP.id,
    val assignedCustomEntryId: String = "",
    val unlockedEntries: List<String> = emptyList(),
    val banned: Boolean = false,
    val lastRoomRewardAtMs: Long = 0L,
    val lastWeeklyRewardAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)
    fun activeFrameEnum(): AvatarFrame = AvatarFrame.fromRaw(activeFrame)
    fun activeEntryEnum(): EntryEffect = EntryEffect.fromRawOrDefault(activeEntry, userId)
    fun effectivePublicId(): String =
        publicId.ifBlank { if (userId.isNotBlank()) generateNumericPublicId(userId) else "" }
    fun computedLevel(): Int = ((coins / 500L).toInt() + unlockedFrames.size + unlockedCustomFrames.size + unlockedEntries.size + 1).coerceIn(1, 99)
}

fun formatCoinsCompact(coins: Long): String {
    return when {
        coins >= 1_000_000_000L -> String.format("%.2fB", coins / 1_000_000_000.0)
        coins >= 1_000_000L -> String.format("%.2fM", coins / 1_000_000.0)
        coins >= 10_000L -> String.format("%.1fK", coins / 1_000.0)
        else -> coins.toString()
    }
}

@Keep
@IgnoreExtraProperties
data class DirectoryUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val publicId: String = "",
    val displayName: String = "",
    val role: String = UserRole.USER.id,
    val activeFrame: String = AvatarFrame.NONE.id,
    val activeCustomFrameId: String = "",
    val activeEntry: String = EntryEffect.SPARKLE_STEP.id,
    val assignedCustomEntryId: String = "",
    val vipEnabled: Boolean = false,
    val banned: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)
    fun activeFrameEnum(): AvatarFrame = AvatarFrame.fromRaw(activeFrame)
    fun activeEntryEnum(): EntryEffect = EntryEffect.fromRawOrDefault(activeEntry, userId)
}

@Keep
@IgnoreExtraProperties
data class DmThread(
    @DocumentId val id: String = "",
    val threadId: String = "",
    val participants: List<String> = emptyList(),
    val userAId: String = "",
    val userBId: String = "",
    val userAName: String = "",
    val userBName: String = "",
    val userAPublicId: String = "",
    val userBPublicId: String = "",
    val userAFrame: String = AvatarFrame.NONE.id,
    val userBFrame: String = AvatarFrame.NONE.id,
    val lastMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun otherUserId(myUid: String): String =
        if (userAId == myUid) userBId else userAId

    fun otherDisplayName(myUid: String): String =
        if (userAId == myUid) userBName else userAName

    fun otherPublicId(myUid: String): String =
        if (userAId == myUid) userBPublicId else userAPublicId

    fun otherFrame(myUid: String): AvatarFrame =
        AvatarFrame.fromRaw(if (userAId == myUid) userBFrame else userAFrame)
}

@Keep
@IgnoreExtraProperties
data class DmMessage(
    @DocumentId val id: String = "",
    val threadId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPublicId: String = "",
    val senderRole: String = UserRole.USER.id,
    val senderFrame: String = AvatarFrame.NONE.id,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class MicThemeOption(
    val id: String,
    val label: String,
    val subtitle: String
) {
    DEFAULT("default", "Default Gold", "Classic Amber & Obsidian mic stage"),
    THEME_TWO("theme_2", "Royal Lavender", "2nd Theme with Electric Violet mic glow"),
    EMERALD_STAGE("emerald", "Emerald Lounge", "Vibrant live emerald glow frame"),
    ROSE_AURORA("rose", "Rose Aurora", "Warm ruby & magenta stage frame"),
    GALLERY("gallery", "Gallery Custom", "Custom wallpaper from phone gallery");

    companion object {
        fun fromRaw(raw: String?): MicThemeOption =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: DEFAULT
    }
}

enum class RoomEffectType(
    val id: String,
    val label: String,
    val emoji: String
) {
    HEART_SHOWER("heart_shower", "Heart Shower", "\uD83D\uDC96"),
    GOLDEN_FIREWORKS("golden_fireworks", "Golden Fireworks", "\uD83C\uDF86"),
    ROSE_PETALS("rose_petals", "Rose Petals", "\uD83C\uDF39"),
    NEON_DISCO("neon_disco", "Neon Disco", "\u26A1"),
    STAR_CONFETTI("star_confetti", "Star Confetti", "\u2728")
}

data class RoomMusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val baseFreqHz: Double
)

@Keep
@IgnoreExtraProperties
data class RoomMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val publicId: String = "",
    val displayName: String = "",
    val role: String = UserRole.USER.id,
    val activeFrame: String = AvatarFrame.NONE.id,
    val activeCustomFrameId: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)
    fun activeFrameEnum(): AvatarFrame = AvatarFrame.fromRaw(activeFrame)
}

@Keep
@IgnoreExtraProperties
data class VoiceRoom(
    @DocumentId val id: String = "",
    val title: String = "",
    val hostName: String = "",
    val hostPublicId: String = "",
    val ownerId: String = "",
    val category: String = RoomCategory.MUSIC_CHAT.label,
    val visibility: String = "public",
    val onlineCount: Long = 1L,
    val micCount: Int = 10,
    val seats: List<String> = List(10) { "" },
    val seatUids: List<String> = List(10) { "" },
    val lockedSeats: List<Long> = emptyList(),
    val mutedSeatIndices: List<Long> = emptyList(),
    val invitedNames: List<String> = emptyList(),
    val announcement: String = "Welcome everyone! Let's chat and have fun!",
    val memberFee: Long = 20L,
    val blacklistedUids: List<String> = emptyList(),
    val guestsAllowed: Boolean = true,
    val micPermission: String = "all",
    val roomLocked: Boolean = false,
    val micThemeId: String = MicThemeOption.DEFAULT.id,
    val noiseReductionEnabled: Boolean = true,
    val giftBannerEnabled: Boolean = true,
    val luckyGiftBannerEnabled: Boolean = true,
    val gameWinBannerEnabled: Boolean = true,
    val giftAnimationEnabled: Boolean = true,
    val frameAnimationEnabled: Boolean = true,
    val entryAnimationEnabled: Boolean = true,
    val chatClearedAtMs: Long = 0L,
    val youtubeUrl: String = "",
    val pkActive: Boolean = false,
    val pkScoreA: Long = 0L,
    val pkScoreB: Long = 0L,
    val luckyBagCoins: Long = 0L,
    val luckyBagRemaining: Int = 0,
    val luckyBagClaimers: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): RoomCategory = RoomCategory.fromRaw(category)

    fun effectiveMicCount(): Int =
        if (micCount in setOf(10, 15, 20, 30)) micCount else maxOf(10, seats.size.coerceAtMost(30))

    fun effectiveHostPublicId(): String =
        hostPublicId.ifBlank { if (ownerId.isNotBlank()) generateNumericPublicId(ownerId) else "1033235" }

    fun effectiveAnnouncement(): String =
        announcement.ifBlank { "Welcome everyone! Let's chat and have fun!" }

    fun micThemeEnum(): MicThemeOption = MicThemeOption.fromRaw(micThemeId)

    fun paddedSeats(): List<String> {
        val count = effectiveMicCount()
        return List(count) { idx -> seats.getOrNull(idx).orEmpty() }
    }

    fun paddedSeatUids(): List<String> {
        val count = effectiveMicCount()
        return List(count) { idx -> seatUids.getOrNull(idx).orEmpty() }
    }

    fun lockedSeatIndices(): Set<Int> {
        val maxIdx = effectiveMicCount() - 1
        return lockedSeats.map { it.toInt() }.filter { it in 0..maxIdx }.toSet()
    }

    fun mutedSeatIndexSet(): Set<Int> {
        val maxIdx = effectiveMicCount() - 1
        return mutedSeatIndices.map { it.toInt() }.filter { it in 0..maxIdx }.toSet()
    }
}

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val roomVisibility: String = "public",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = UserRole.USER.id,
    val entryEffect: String = "",
    val customEntryId: String = "",
    val customGiftId: String = "",
    val bannerCategory: String = "",
    val text: String = "",
    val giftMessage: Boolean = false,
    val vipSender: Boolean = false,
    val giftEmoji: String = "",
    val giftName: String = "",
    val giftCoins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun senderRoleEnum(): UserRole = UserRole.fromRaw(senderRole)
    fun entryEffectEnum(): EntryEffect? = EntryEffect.fromRaw(entryEffect)
}

@Keep
@IgnoreExtraProperties
data class CatRound(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pickedTreat: String = "fish",
    val winningTreat: String = "fish",
    val stakeCoins: Long = 10L,
    val payoutCoins: Long = 0L,
    val won: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameRound(
    @DocumentId val id: String = "",
    val userId: String = "",
    val gameId: String = PartyGame.LUCKY_DICE.id,
    val choiceLabel: String = "",
    val resultLabel: String = "",
    val stakeCoins: Long = 10L,
    val payoutCoins: Long = 0L,
    val outcomeType: String = "loss",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class PartyGame(
    val id: String,
    val title: String,
    val emoji: String,
    val description: String
) {
    GREEDY_CAT("greedy_cat", "Greedy Cat", "\uD83D\uDC31", "Choose chips & pick food on the wheel • 70% Win / 30% Loss, up to x45!"),
    LUCKY_DICE("lucky_dice", "Lucky Dice", "\uD83C\uDFB2", "Bet Low/Mid/High (2x) or Jackpot 6 (4x), plus 0.5x near-miss"),
    TREASURE_SPIN("treasure_spin", "Royal Wheel", "\uD83C\uDFA1", "Bet Crown (3.5x), Ruby (2.2x) or Coin (1.4x) with 0.5x return");
}

enum class DiceBetOption(
    val id: String,
    val label: String,
    val emoji: String,
    val multiplier: Double,
    val winningRolls: Set<Int>
) {
    LOW("low", "Low 1-2", "1\uFE0F\u20E3-2\uFE0F\u20E3", 2.0, setOf(1, 2)),
    MID("mid", "Mid 3-4", "3\uFE0F\u20E3-4\uFE0F\u20E3", 2.0, setOf(3, 4)),
    HIGH("high", "High 5-6", "5\uFE0F\u20E3-6\uFE0F\u20E3", 2.0, setOf(5, 6)),
    EXACT_SIX("exact_six", "Lucky 6", "\uD83C\uDFAF", 4.0, setOf(6));
}

enum class WheelBetOption(
    val id: String,
    val label: String,
    val emoji: String,
    val multiplier: Double
) {
    COIN("coin", "Silver Coin", "\uD83E\uDE99", 1.5),
    RUBY("ruby", "Ruby Gem", "\uD83D\uDC8E", 2.4),
    CROWN("crown", "Royal Crown", "\uD83D\uDC51", 3.5);
}

data class RoomGameOutcome(
    val game: PartyGame,
    val choiceLabel: String,
    val resultLabel: String,
    val stakeCoins: Long,
    val payoutCoins: Long,
    val netCoins: Long,
    val outcomeType: String, // "win", "partial", "loss"
    val newBalance: Long
)

data class GiftItem(
    val id: String,
    val name: String,
    val emoji: String,
    val coins: Long,
    val isLuxury: Boolean = false,
    val customAssetId: String = ""
)

data class GiftRecipient(
    val key: String,
    val uid: String = "",
    val displayName: String,
    val subtitle: String
)

data class UserSocialStats(
    val giftingCoins: Long = 0L,
    val friendsCount: Int = 0,
    val followersCount: Int = 0,
    val isFollowing: Boolean = false,
    val isFriend: Boolean = false
)

enum class CatTreat(
    val id: String,
    val label: String,
    val emoji: String,
    val multiplier: Int,
    val isFruit: Boolean
) {
    APPLE("apple", "Apple", "\uD83C\uDF4E", 5, true),
    LEMON("lemon", "Lemon", "\uD83C\uDF4B", 5, true),
    STRAWBERRY("strawberry", "Strawberry", "\uD83C\uDF53", 5, true),
    MANGO("mango", "Mango", "\uD83E\uDD6D", 5, true),
    FISH("fish", "Fish", "\uD83D\uDC1F", 10, false),
    BURGER("burger", "Burger", "\uD83C\uDF54", 15, false),
    PIZZA("pizza", "Pizza", "\uD83C\uDF55", 25, false),
    CHICKEN("chicken", "Chicken", "\uD83C\uDF57", 45, false);

    companion object {
        fun fromId(raw: String?): CatTreat {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return when (clean) {
                "milk" -> LEMON
                "tuna" -> PIZZA
                else -> entries.firstOrNull { it.id == clean } ?: APPLE
            }
        }

        fun listFromRaw(raw: String?): List<CatTreat> {
            if (raw.isNullOrBlank()) return listOf(APPLE)
            val parsed = raw.split(",").mapNotNull { token ->
                val trimmed = token.trim().lowercase()
                when (trimmed) {
                    "" -> null
                    "milk" -> LEMON
                    "tuna" -> PIZZA
                    else -> entries.firstOrNull { it.id == trimmed }
                }
            }.distinct()
            return if (parsed.isEmpty()) listOf(APPLE) else parsed
        }

        fun fruitTreats(): List<CatTreat> = entries.filter { it.isFruit }
        fun feastTreats(): List<CatTreat> = entries.filter { !it.isFruit }
    }
}

data class CatGameOutcome(
    val pickedTreats: List<CatTreat>,
    val winningTreat: CatTreat,
    val chipStake: Long,
    val stakeCoins: Long,
    val payoutCoins: Long,
    val won: Boolean,
    val newBalance: Long
)

data class GiftBannerEvent(
    val id: String,
    val senderName: String,
    val giftEmoji: String,
    val giftName: String,
    val summaryText: String,
    val coins: Long,
    val entryEffect: EntryEffect? = null,
    val customEntryId: String = "",
    val customGiftId: String = "",
    val bannerCategory: String = "gift"
)

data class ActiveRoomEntryOverlay(
    val eventId: String,
    val userName: String,
    val customEntryAsset: CustomEntryAsset? = null,
    val fallbackEntryEffect: EntryEffect? = null
)

data class ActiveRoomGiftOverlay(
    val eventId: String,
    val senderName: String,
    val giftName: String,
    val giftEmoji: String,
    val totalCoins: Long,
    val customGiftAsset: CustomGiftAsset? = null
)

object PartyCatalog {
    val gifts = listOf(
        GiftItem(id = "rose", name = "Rose", emoji = "\uD83C\uDF39", coins = 10L),
        GiftItem(id = "chai", name = "Chai", emoji = "\u2615", coins = 20L),
        GiftItem(id = "butterfly", name = "Butterfly", emoji = "\uD83E\uDD8B", coins = 30L),
        GiftItem(id = "mic_drop", name = "Mic Drop", emoji = "\uD83C\uDFA4", coins = 50L),
        GiftItem(id = "cake", name = "Party Cake", emoji = "\uD83C\uDF82", coins = 100L),
        GiftItem(id = "crown", name = "Crown", emoji = "\uD83D\uDC51", coins = 150L, isLuxury = true),
        GiftItem(id = "diamond", name = "Diamond", emoji = "\uD83D\uDC8E", coins = 200L, isLuxury = true),
        GiftItem(id = "princess", name = "Princess", emoji = "\uD83D\uDC78", coins = 300L, isLuxury = true),
        GiftItem(id = "tiger", name = "Tiger", emoji = "\uD83D\uDC2F", coins = 500L, isLuxury = true),
        GiftItem(id = "lion", name = "Lion", emoji = "\uD83E\uDD81", coins = 800L, isLuxury = true),
        GiftItem(id = "supercar", name = "Supercar", emoji = "\uD83C\uDFCE\uFE0F", coins = 1200L, isLuxury = true),
        GiftItem(id = "rocket", name = "Rocket", emoji = "\uD83D\uDE80", coins = 1500L, isLuxury = true),
        GiftItem(id = "castle_city", name = "Castle City", emoji = "\uD83C\uDFF0", coins = 2500L, isLuxury = true),
        GiftItem(id = "dragon", name = "Fire Dragon", emoji = "\uD83D\uDC09", coins = 5000L, isLuxury = true),
        GiftItem(id = "galaxy_crown", name = "Galaxy VIP", emoji = "\uD83C\uDF0C", coins = 10000L, isLuxury = true),
        GiftItem(id = "royal_yacht", name = "Royal Yacht", emoji = "\uD83D\uDEE5\uFE0F", coins = 250_000L, isLuxury = true),
        GiftItem(id = "imperial_palace", name = "Imperial Palace", emoji = "\uD83C\uDFEF", coins = 500_000L, isLuxury = true),
        GiftItem(id = "emperor_galaxy", name = "Emperor Crown", emoji = "\uD83D\uDC51", coins = 10_000_000L, isLuxury = true)
    )

    val catStakes = listOf(10L, 50L, 100L, 250L, 500L, 1000L)

    val starterFriendSuggestions = listOf("Riya", "Kabir", "Meera", "Arjun", "Zoya", "Dev")

    val micTierPrices: List<Pair<Int, Long>> = listOf(
        10 to 0L,
        15 to 100_000L,
        20 to 300_000L,
        30 to 500_000L
    )

    val musicTracks: List<RoomMusicTrack> = listOf(
        RoomMusicTrack("lofi_night", "Midnight Lo-Fi Lounge", "DJ Aarav", 261.63),
        RoomMusicTrack("amber_chill", "Amber Gold Vibes", "Studio Chill", 293.66),
        RoomMusicTrack("party_pulse", "Party Night Pulse", "DJ Bass", 329.63),
        RoomMusicTrack("starlight_acoustic", "Starlight Acoustic", "Riya Live", 349.23)
    )

    val quickEmojis: List<String> = listOf(
        "\uD83D\uDE00", "\uD83D\uDE02", "\uD83D\uDE0D", "\uD83D\uDD25", "\uD83C\uDF89",
        "\uD83D\uDC4F", "\u2764\uFE0F", "\uD83D\uDC51", "\uD83C\uDFB5", "\uD83C\uDF39"
    )
}

@Keep
@IgnoreExtraProperties
data class AppShareConfig(
    val apkDownloadUrl: String = "",
    val releaseNote: String = "Tap Download APK or Share APK directly to another phone",
    @ServerTimestamp val updatedAt: Timestamp? = null
)
