package spike

sealed interface S {
    class Pub : S
    private class Priv : S
    object Obj : S
}

class Top : S
private class PrivTop : S
internal class IntTop : S

sealed class SC {
    class A : SC()
    private class B : SC()
}

sealed interface Mid : S
class MidImpl : Mid
private class MidPriv : Mid
