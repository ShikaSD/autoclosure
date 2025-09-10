# Autoclosure compiler plugin prototype

Example:
```
import me.shika.autoclosure.autoclosure
                
inline fun test(@autoclosure i: () -> Int): Int = i()

fun main(): Int = test(42)
```
