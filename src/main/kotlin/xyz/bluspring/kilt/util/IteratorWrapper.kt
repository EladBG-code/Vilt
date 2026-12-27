// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.util

/** An iterator over what [modifier] makes of each element. The elements it gives null for are left out. */
class IteratorWrapper<T>(private val original: MutableIterator<T>, private val modifier: (T?) -> T?) : MutableIterator<T> {
    private var upcoming: T? = null

    override fun next(): T {
        if (!this.hasNext())
            throw NoSuchElementException()

        val value = this.upcoming!!
        this.upcoming = null
        return value
    }

    override fun hasNext(): Boolean {
        while (this.upcoming == null && this.original.hasNext())
            this.upcoming = this.modifier(this.original.next())

        return this.upcoming != null
    }

    override fun remove() {
        this.original.remove()
    }
}
