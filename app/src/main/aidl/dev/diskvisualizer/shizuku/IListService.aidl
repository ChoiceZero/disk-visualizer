package dev.diskvisualizer.shizuku;

// Runs in a Shizuku user service (as the shell user), which can read Android/data and Android/obb.
interface IListService {
    // Shizuku calls this transaction to stop the service.
    void destroy() = 16777114;

    // Lists a folder in the EntryStream format, streamed through a pipe.
    ParcelFileDescriptor list(String path) = 1;
}
