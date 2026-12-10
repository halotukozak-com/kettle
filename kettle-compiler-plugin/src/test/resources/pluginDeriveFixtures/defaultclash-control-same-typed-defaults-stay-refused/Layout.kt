package kettle.sample

fun layout(
    frameRate: Int = 5,
    spacing: Int = 1,
    padding: Int = 2,
    cell: (Int) -> String,
): String = "$frameRate:$spacing:$padding:${cell(frameRate + spacing + padding)}"
