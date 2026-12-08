package dev.diskvisualizer.shizuku;

// Runs in a Shizuku user service (as the shell user), which can read Android/data and Android/obb.
interface IListService {
    // Shizuku calls this transaction to stop the service.
    void destroy() = 16777114;

    // Lists a folder in the EntryStream format, streamed through a pipe.
    ParcelFileDescriptor list(String path) = 1;

    // Modification time in milliseconds, or -1 when the path doesn't exist.
    long modified(String path) = 2;

    // Deletes a file or folder. Returns true when nothing is left.
    boolean delete(String path) = 3;

    // Gives the app usage access (appops GET_USAGE_STATS), so it can read every app's storage totals.
    // Returns true when the shell accepted it.
    boolean grantUsageAccess(String packageName) = 4;
}
