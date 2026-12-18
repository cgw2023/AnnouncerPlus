/*
 * This file is part of AnnouncerPlus, licensed under the MIT License.
 *
 * Copyright (c) 2020-2024 Jason Penilla
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package xyz.jpenilla.announcerplus.command.argument

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.incendo.cloud.context.CommandContext
import org.incendo.cloud.context.CommandInput
import org.incendo.cloud.kotlin.extension.parserDescriptor
import org.incendo.cloud.parser.ArgumentParseResult
import org.incendo.cloud.parser.ArgumentParser
import org.incendo.cloud.suggestion.BlockingSuggestionProvider
import xyz.jpenilla.announcerplus.command.BukkitCommander
import xyz.jpenilla.announcerplus.command.Commander
import xyz.jpenilla.announcerplus.util.failure

data class PlayerList(val players: Collection<Player>)

fun playerListParser() = parserDescriptor(PlayerListParser())

class PlayerListParser : ArgumentParser<Commander, PlayerList>, BlockingSuggestionProvider.Strings<Commander> {
  override fun parse(
    context: CommandContext<Commander>,
    inputQueue: CommandInput
  ): ArgumentParseResult<PlayerList> {
    val input = inputQueue.readString()
    val sender = (context.sender() as? BukkitCommander)?.commandSender
    val visiblePlayers = Bukkit.getOnlinePlayers().filter { player ->
      sender !is Player || sender === player || sender.canSee(player)
    }
    val selected = mutableListOf<Player>()

    for (token in input.split(',')) {
      if (token.isBlank()) {
        return failure(Component.text("Invalid player selector: $input"))
      }
      when {
        token == "@a" || token == "@e" -> selected += visiblePlayers
        token == "@p" -> {
          val nearest = (sender as? Player)?.let { origin ->
            visiblePlayers.minByOrNull { it.location.distanceSquared(origin.location) }
          } ?: visiblePlayers.firstOrNull()
          if (nearest == null) {
            return failure(Component.text("No players found for selector: $token"))
          }
          selected += nearest
        }
        token == "@r" -> visiblePlayers.randomOrNull()?.let(selected::add)
        token == "@s" -> {
          if (sender is Player) {
            selected += sender
          } else {
            return failure(Component.text("@s can only be used by a player"))
          }
        }
        token.startsWith("@") -> return failure(Component.text("Unsupported player selector: $token"))
        else -> {
          val player = Bukkit.getPlayerExact(token)
          if (player == null || (sender is Player && sender !== player && !sender.canSee(player))) {
            return failure(Component.text("No such player: $token"))
          }
          selected += player
        }
      }
    }

    return ArgumentParseResult.success(PlayerList(selected.distinctBy { it.uniqueId }))
  }

  override fun stringSuggestions(
    context: CommandContext<Commander>,
    input: CommandInput
  ): List<String> = Bukkit.getOnlinePlayers().map(Player::getName) + listOf("@a", "@p", "@r", "@s")
}
