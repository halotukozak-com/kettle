package kettle.consumer.unsignedarrays

import kettle.sample.*
import kotlin.collections.*
import kotlin.collections.unsigned.*
import kotlin.sequences.*

object Consumer:
  def search: String =
    val sorted = ints()
    sorted.sort(1)
    scala.List(render(sorted), sorted.binarySearch(three()), sorted.binarySearch(three(), 1)).mkString(" ")

  def fills: String =
    val all = ints()
    all.fill(nine())
    val tail = ints()
    tail.fill(nine(), 2)
    val long = longs()
    long.fill(threeLong(), 3)
    scala.List(render(all), render(tail), renderLongs(long)).mkString(" ")

  def copies: String =
    val source = ints()
    scala.List(
      render(source.copyInto(blank())),
      render(source.copyInto(blank(), 2)),
      render(source.copyInto(blank(), 1, 2))
    ).mkString(" ")

  def sums: String =
    scala.List(
      bytes().sum(),
      shorts().sum(),
      words().sumOf((s: String) => length(s))
    ).mkString(" ")

  def run: String = scala.List(search, fills, copies, sums).mkString(" | ")
