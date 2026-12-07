package dev.diskvisualizer

import dev.diskvisualizer.scan.Volumes
import org.junit.Assert.assertEquals
import org.junit.Test

class VolumesTest {
    @Test
    fun partitionMountsFindsOemPartitionsAndSkipsVirtualAndStorageMounts() {
        val mounts = """
            /dev/block/dm-6 / erofs ro,seclabel 0 0
            tmpfs /dev tmpfs rw,seclabel,nosuid 0 0
            proc /proc proc rw,relatime 0 0
            /dev/block/dm-7 /vendor erofs ro,seclabel 0 0
            /dev/block/sda11 /vendor/firmware_mnt vfat ro,context=u:object_r:firmware_file:s0 0 0
            /dev/block/dm-12 /my_product erofs ro,seclabel 0 0
            /dev/block/dm-13 /my_heytap ext4 ro,seclabel 0 0
            /dev/block/dm-14 /prism\040extra ext4 ro,seclabel 0 0
            /dev/block/loop3 /apex/com.android.tzdata@351000000 ext4 ro 0 0
            /dev/block/loop4 /bootstrap-apex/com.android.runtime@1 ext4 ro 0 0
            /dev/block/dm-40 /data_mirror/data_ce/null ext4 rw 0 0
            /dev/block/dm-3 /metadata ext4 rw 0 0
            /dev/block/dm-40 /data f2fs rw,lazytime 0 0
            /dev/block/dm-40 /data/user/0 f2fs rw,lazytime 0 0
            /dev/fuse /storage/emulated fuse rw,lazytime 0 0
            /dev/block/vold/public:8,1 /mnt/media_rw/1234-ABCD vfat rw 0 0
            tmpfs /apex tmpfs rw,seclabel 0 0
        """.trimIndent()
        assertEquals(listOf("/vendor", "/my_product", "/my_heytap", "/prism extra", "/metadata"), Volumes.partitionMounts(mounts))
    }
}
