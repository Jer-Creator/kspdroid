/**
 * proc_utils.cpp — utilitas baca /proc untuk info proses game.
 */
#include <string>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <unistd.h>

namespace procutil {

/** Baca RSS (Resident Set Size) proses dalam MB. */
int mem_mb(int pid) {
    if (pid <= 0) return 0;
    char path[64];
    snprintf(path, sizeof(path), "/proc/%d/status", pid);
    FILE* f = fopen(path, "r");
    if (!f) return 0;

    char line[256];
    long rssPages = 0;
    while (fgets(line, sizeof(line), f)) {
        if (strncmp(line, "VmRSS:", 6) == 0) {
            sscanf(line + 6, "%ld", &rssPages);
            break;
        }
    }
    fclose(f);
    long pageKb = sysconf(_SC_PAGESIZE) / 1024;
    if (pageKb <= 0) pageKb = 4;
    return (int)(rssPages * pageKb / 1024);
}

} // namespace procutil
