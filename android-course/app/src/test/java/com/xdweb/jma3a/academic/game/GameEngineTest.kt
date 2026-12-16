package com.xdweb.jma3a.academic.game

import com.xdweb.jma3a.academic.setup.GameMode
import com.xdweb.jma3a.academic.setup.GameSetup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class GameEngineTest {
    private val threePlayers = listOf("Ari", "Bela", "Cem")
    private val fourPlayers = listOf("Ari", "Bela", "Cem", "Dana")
    private val sixPlayers = listOf("Ari", "Bela", "Cem", "Dana", "Eli", "Farah")

    private val words = WordPayload(
        categoryId = "food",
        normalWords = mapOf("ar" to "قَهْوَة", "fr" to "café", "en" to "coffee", "it" to "caffè"),
        undercoverWords = mapOf("ar" to "شاي", "fr" to "thé", "en" to "tea", "it" to "tè"),
    )

    @Test
    fun threePlayerClassicAssignsExactlyOneOutsiderWithoutAWord() {
        val round = GameSession(GameSetup(threePlayers, GameMode.CLASSIC, false), random = Random(3))
            .startRound(words)
        val reveals = revealAll(round)

        assertEquals(1, reveals.count { it.role == RevealedRole.OUTSIDER })
        assertEquals(1, reveals.count { it.word == null })
        assertEquals(2, reveals.count { it.role == RevealedRole.CIVILIAN && it.word == "coffee" })
    }

    @Test
    fun undercoverWithoutMrWhiteGetsOneRelatedWordWithoutRoleDisclosure() {
        val round = GameSession(GameSetup(fourPlayers, GameMode.UNDERCOVER, false), random = Random(9))
            .startRound(words)
        val reveals = revealAll(round)

        assertEquals(1, reveals.count { it.word == "tea" })
        assertEquals(3, reveals.count { it.word == "coffee" })
        assertTrue(reveals.all { it.role == RevealedRole.CIVILIAN })
    }

    @Test
    fun fourPlayerUndercoverMrWhiteHasDistinctUniqueRoles() {
        val round = GameSession(GameSetup(fourPlayers, GameMode.UNDERCOVER, true), random = Random(12))
            .startRound(words)
        val reveals = revealAll(round)

        assertEquals(1, reveals.count { it.word == "tea" })
        assertEquals(1, reveals.count { it.role == RevealedRole.MR_WHITE })
        assertEquals(3, reveals.count { it.role == RevealedRole.CIVILIAN })
        assertTrue(reveals.single { it.role == RevealedRole.MR_WHITE }.word == null)
        val white = reveals.single { it.role == RevealedRole.MR_WHITE }.player
        round.beginVoting()
        completeVotes(round, white)
        round.submitMrWhiteGuess("coffee", "en")
        assertEquals(1, round.state.outcome?.roles?.values?.count { it == RevealedRole.UNDERCOVER })
        assertEquals(1, round.state.outcome?.roles?.values?.count { it == RevealedRole.MR_WHITE })
        assertNotEquals(white, round.state.outcome?.roles?.entries?.single { it.value == RevealedRole.UNDERCOVER }?.key)
    }

    @Test
    fun rejectsInvalidOutsiderCountsAndMrWhiteCombinations() {
        assertThrows(InvalidGameConfigurationException::class.java) {
            GameSession(GameSetup(threePlayers, GameMode.CLASSIC, false), RoundOptions(outsiderCount = 0))
        }
        assertThrows(InvalidGameConfigurationException::class.java) {
            GameSession(GameSetup(fourPlayers, GameMode.CLASSIC, false), RoundOptions(outsiderCount = 2))
        }
        assertThrows(InvalidGameConfigurationException::class.java) {
            GameSession(GameSetup(sixPlayers, GameMode.UNDERCOVER, true), RoundOptions(outsiderCount = 2))
        }
        assertThrows(InvalidGameConfigurationException::class.java) {
            GameSession(GameSetup(threePlayers, GameMode.CLASSIC, true))
        }
    }

    @Test
    fun validatesAllFourSupportedWordLanguages() {
        assertEquals(setOf("ar", "fr", "en", "it"), GameLanguages.codes)
        val normalByLanguage = mapOf("ar" to "قَهْوَة", "fr" to "café", "en" to "coffee", "it" to "caffè")
        GameLanguages.codes.forEach { language ->
            val round = GameSession(GameSetup(threePlayers, GameMode.CLASSIC, false), random = Random(4))
                .startRound(words)
            val reveals = revealAll(round, language)
            assertEquals(2, reveals.count { it.word == normalByLanguage.getValue(language) })
            val target = round.state.players.first()
            round.beginVoting()
            completeVotes(round, target)
            assertEquals(normalByLanguage.getValue(language), round.resultWords(language).first)
            assertThrows(IllegalArgumentException::class.java) { round.resultWords("es") }
        }

        val session = GameSession(GameSetup(threePlayers, GameMode.CLASSIC, false), random = Random(4))
        assertThrows(InvalidGameConfigurationException::class.java) {
            session.startRound(words.copy(normalWords = words.normalWords - "it"))
        }
    }

    @Test
    fun stateDoesNotExposeOtherPlayersSecretsAndRevealIsSequential() {
        val round = GameSession(GameSetup(sixPlayers, GameMode.UNDERCOVER, false), RoundOptions(outsiderCount = 2), Random(5))
            .startRound(words)
        val unrevealed = round.state
        assertEquals(RoundPhase.REVEAL, unrevealed.phase)
        assertNull(unrevealed.outcome)
        assertFalse(unrevealed.currentRevealVisible)
        assertThrows(IllegalStateException::class.java) { round.advanceReveal() }

        val firstReveal = round.showCurrentReveal("fr")
        assertEquals(unrevealed.currentPlayer, firstReveal.player)
        assertTrue(firstReveal.word == "café" || firstReveal.word == "thé")
        assertTrue(round.state.currentRevealVisible)
        round.advanceReveal()
        assertFalse(round.state.currentRevealVisible)
        assertNotEquals(firstReveal.player, round.state.currentPlayer)
    }

    @Test
    fun votesArePrivateValidatedAndOnlyCompleteAfterEveryPlayerVotes() {
        val round = GameSession(GameSetup(threePlayers, GameMode.CLASSIC, false), random = Random(2))
            .startRound(words)
        revealAll(round)
        round.beginVoting()

        assertThrows(IllegalArgumentException::class.java) { round.submitVote("nobody", "Ari") }
        assertThrows(IllegalArgumentException::class.java) { round.submitVote("Ari", "nobody") }
        assertThrows(IllegalArgumentException::class.java) { round.submitVote("Ari", "Ari") }
        round.submitVote("Ari", "Bela")
        assertEquals(1, round.state.votesSubmitted)
        assertTrue(round.state.nextVoter != null && round.state.nextVoter != "Ari")
        assertNull(round.state.outcome)
        assertEquals(RoundPhase.VOTING, round.state.phase)
        assertThrows(IllegalArgumentException::class.java) { round.submitVote("Ari", "Cem") }
    }

    @Test
    fun tiedVoteHasNoWinnerAndDoesNotChangeScore() {
        val session = GameSession(GameSetup(fourPlayers, GameMode.CLASSIC, false), random = Random(20))
        val round = session.startRound(words)
        revealAll(round)
        round.beginVoting()
        fourPlayers.forEachIndexed { index, player ->
            round.submitVote(player, fourPlayers[(index + 1) % fourPlayers.size])
        }

        assertEquals(RoundPhase.COMPLETE, round.state.phase)
        assertEquals(ResultReason.TIE, round.state.outcome?.reason)
        assertNull(round.state.outcome?.winner)
        assertEquals(4, round.state.outcome?.leaders?.size)
        assertEquals(SessionScore(), session.score)
    }

    @Test
    fun uniqueOutsiderVoteAwardsGroupPointAndCannotScoreTwice() {
        val session = GameSession(GameSetup(threePlayers, GameMode.CLASSIC, false), random = Random(13))
        val round = session.startRound(words)
        val outsider = revealAll(round).single { it.role == RevealedRole.OUTSIDER }.player
        round.beginVoting()
        completeVotes(round, outsider)

        assertEquals(ResultReason.CAUGHT_CLASSIC, round.state.outcome?.reason)
        assertEquals(WinningSide.GROUP, round.state.outcome?.winner)
        assertEquals(SessionScore(group = 1), session.score)
        assertThrows(IllegalStateException::class.java) { round.submitVote("Ari", "Bela") }
        assertEquals(SessionScore(group = 1), session.score)
    }

    @Test
    fun caughtUndercoverAwardsGroupPointWithUndercoverReason() {
        val session = GameSession(GameSetup(fourPlayers, GameMode.UNDERCOVER, false), random = Random(15))
        val round = session.startRound(words)
        val undercover = revealAll(round).single { it.word == "tea" }.player
        round.beginVoting()
        completeVotes(round, undercover)

        assertEquals(ResultReason.CAUGHT_UNDERCOVER, round.state.outcome?.reason)
        assertEquals(WinningSide.GROUP, round.state.outcome?.winner)
        assertEquals(SessionScore(group = 1), session.score)
    }

    @Test
    fun votingForCivilianAwardsHiddenPointWithWrongVoteReason() {
        val session = GameSession(GameSetup(threePlayers, GameMode.CLASSIC, false), random = Random(16))
        val round = session.startRound(words)
        val civilian = revealAll(round).first { it.role == RevealedRole.CIVILIAN }.player
        round.beginVoting()
        completeVotes(round, civilian)

        assertEquals(ResultReason.WRONG_VOTE, round.state.outcome?.reason)
        assertEquals(WinningSide.HIDDEN, round.state.outcome?.winner)
        assertEquals(SessionScore(hidden = 1), session.score)
    }

    @Test
    fun mrWhiteCorrectGuessUsesSelectedLanguageAndCanBeSubmittedOnlyOnce() {
        val session = GameSession(GameSetup(fourPlayers, GameMode.UNDERCOVER, true), random = Random(17))
        val round = session.startRound(words)
        val white = revealAll(round).single { it.role == RevealedRole.MR_WHITE }.player
        round.beginVoting()
        completeVotes(round, white)

        assertEquals(RoundPhase.MR_WHITE_GUESS, round.state.phase)
        assertEquals(white, round.state.guessingPlayer)
        assertNull(round.state.outcome)
        assertEquals(SessionScore(), session.score)
        round.submitMrWhiteGuess("  CAFE\u0301   ", "fr")

        assertEquals(RoundPhase.COMPLETE, round.state.phase)
        assertEquals(ResultReason.MR_WHITE_CORRECT, round.state.outcome?.reason)
        assertEquals(WinningSide.HIDDEN, round.state.outcome?.winner)
        assertEquals(SessionScore(hidden = 1), session.score)
        assertThrows(IllegalStateException::class.java) { round.submitMrWhiteGuess("coffee", "en") }
    }

    @Test
    fun mrWhiteIncorrectGuessAwardsGroupPoint() {
        val session = GameSession(GameSetup(fourPlayers, GameMode.UNDERCOVER, true), random = Random(18))
        val round = session.startRound(words)
        val white = revealAll(round).single { it.role == RevealedRole.MR_WHITE }.player
        round.beginVoting()
        completeVotes(round, white)
        round.submitMrWhiteGuess("tea", "en")

        assertEquals(ResultReason.MR_WHITE_WRONG, round.state.outcome?.reason)
        assertEquals(WinningSide.GROUP, round.state.outcome?.winner)
        assertEquals(SessionScore(group = 1), session.score)
    }

    @Test
    fun arabicGuessNormalizationIgnoresDiacriticsAndWhitespace() {
        val round = GameSession(GameSetup(fourPlayers, GameMode.UNDERCOVER, true), random = Random(19))
            .startRound(words)
        val white = revealAll(round).single { it.role == RevealedRole.MR_WHITE }.player
        round.beginVoting()
        completeVotes(round, white)
        round.submitMrWhiteGuess("  قهوة  ", "ar")

        assertEquals(ResultReason.MR_WHITE_CORRECT, round.state.outcome?.reason)
    }

    @Test
    fun replayResetsRoundStatePreservesScoresAndNewGameResetClearsThem() {
        val session = GameSession(GameSetup(threePlayers, GameMode.CLASSIC, false), random = Random(31))
        val first = session.startRound(words)
        val outsider = revealAll(first).single { it.role == RevealedRole.OUTSIDER }.player
        first.beginVoting()
        completeVotes(first, outsider)
        assertEquals(SessionScore(group = 1), session.score)

        val replay = session.replay(words)
        assertEquals(RoundPhase.REVEAL, replay.state.phase)
        assertEquals(0, replay.state.votesSubmitted)
        assertNull(replay.state.outcome)
        assertEquals(SessionScore(group = 1), session.score)

        session.resetForNewGame()
        assertEquals(SessionScore(), session.score)
        assertNull(session.activeRound)
    }

    @Test
    fun questionPairsNeverSelfPairAndAvoidImmediateRepeat() {
        val previous = QuestionPair("Ari", "Bela")
        val pairs = QuestionPairing.buildQuestionPairQueue(sixPlayers, previous, Random(42))

        assertEquals(sixPlayers.toSet(), pairs.map { it.asker }.toSet())
        assertTrue(pairs.all { it.asker != it.target })
        assertNotEquals(previous, pairs.first())
        assertNotEquals(previous.asker, pairs.first().asker)
        assertNotEquals(previous.target, pairs.first().target)
    }

    @Test
    fun roleAndQuestionRandomizationAreReproducibleWithSeededRandom() {
        fun revealSequence(seed: Long): List<PrivateReveal> {
            val round = GameSession(
                GameSetup(sixPlayers, GameMode.UNDERCOVER, false),
                RoundOptions(outsiderCount = 2),
                Random(seed),
            ).startRound(words)
            return revealAll(round)
        }

        assertEquals(revealSequence(99), revealSequence(99))
        assertEquals(
            QuestionPairing.buildQuestionPairQueue(sixPlayers, random = Random(99)),
            QuestionPairing.buildQuestionPairQueue(sixPlayers, random = Random(99)),
        )
    }

    private fun revealAll(round: GameRound, language: String = "en"): List<PrivateReveal> {
        val reveals = mutableListOf<PrivateReveal>()
        while (round.state.phase == RoundPhase.REVEAL) {
            reveals += round.showCurrentReveal(language)
            round.advanceReveal()
        }
        return reveals
    }

    private fun completeVotes(round: GameRound, target: String) {
        round.state.players.forEach { voter ->
            val voteTarget = if (voter != target) target else round.state.players.first { it != voter }
            round.submitVote(voter, voteTarget)
        }
    }
}
