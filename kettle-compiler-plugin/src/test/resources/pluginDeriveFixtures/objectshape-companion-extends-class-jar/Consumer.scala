package kettle.consumer.shapesix
import kettle.shapesix.*

object Consumer:
  def run: String =
    List(
      Json.Default.render(2), Json.render(3), new Json(true).render(4), Json(true).render(5),
      isDefault(Json), isDefault(Json.Default), renderWith(Json), renderWith(Json.Default)
    ).mkString("|")
