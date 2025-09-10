import me.shika.autoclosure.autoclosure
import org.junit.Test

class AutoclosureTest {
    @Test
    fun test() {
        fn(0, 1)
    }
}

fun fn(param: Int, @autoclosure lambda: () -> Int) {
    lambda()
}
