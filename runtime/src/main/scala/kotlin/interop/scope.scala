package kotlin.interop

inline def repeat(times: Int)(inline action: Int => Unit): Unit =
  var i = 0
  while i < times do
    action(i); i += 1
