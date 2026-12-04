// language: C++, target: Android arm64-v8a
#include <iostream>
#include <fstream>
#include <string>
#include <vector>
#include <sstream>
#include <sys/uio.h>
#include <unistd.h>
#include <fcntl.h>
#include <sys/stat.h>
#include <thread>
#include <chrono>
#include <cmath>
#include <sys/system_properties.h>
#include <android/log.h>

#define LOG_TAG "LunarDaemon"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

// ==========================================================
// OFFSETS DO FREE FIRE (AQUI VOCÊ PRECISA ATUALIZAR)
// ==========================================================
const uintptr_t OFFSET_PLAYER_MANAGER = 0x0; // Coloque o Offset real
const uintptr_t OFFSET_LOCAL_PLAYER = 0x0;   // Coloque o Offset real
const uintptr_t OFFSET_ENTITY_LIST = 0x0;    // Coloque o Offset real
const uintptr_t OFFSET_POS = 0x0;            // Coloque o Offset real
const uintptr_t OFFSET_TEAM = 0x0;           // Coloque o Offset real
const uintptr_t OFFSET_HEALTH = 0x0;         // Coloque o Offset real
const uintptr_t OFFSET_VIEW_MATRIX = 0x0;    // Coloque o Offset real

int get_pid(const std::string& package_name) {
    std::string cmd = "pidof " + package_name;
    FILE* fp = popen(cmd.c_str(), "r");
    if (!fp) return -1;
    int pid = -1;
    if (fscanf(fp, "%d", &pid) != 1) pid = -1;
    pclose(fp);
    return pid;
}

uintptr_t get_module_base(int pid, const std::string& module_name) {
    std::ifstream maps("/proc/" + std::to_string(pid) + "/maps");
    std::string line;
    while (std::getline(maps, line)) {
        if (line.find(module_name) != std::string::npos) {
            size_t pos = line.find('-');
            return std::stoull(line.substr(0, pos), nullptr, 16);
        }
    }
    return 0;
}

bool read_mem(int pid, uintptr_t addr, void* buffer, size_t size) {
    if (addr == 0) return false;
    struct iovec local[1];
    struct iovec remote[1];
    local[0].iov_base = buffer;
    local[0].iov_len = size;
    remote[0].iov_base = (void*)addr;
    remote[0].iov_len = size;
    ssize_t nread = process_vm_readv(pid, local, 1, remote, 1, 0);
    return nread == size;
}

struct Vec3 { float x, y, z; };
struct Matrix4x4 { float m[16]; };

void daemon_loop() {
    std::string package = "com.dts.freefireth"; // Ou freefiremax
    const char* pipe_path = "/data/local/tmp/lunar_esp";
    mkfifo(pipe_path, 0666);

    int pipe_fd = open(pipe_path, O_WRONLY | O_NONBLOCK);
    if (pipe_fd < 0) {
        LOGI("Erro ao abrir o pipe");
        return;
    }

    while (true) {
        int pid = get_pid(package);
        if (pid == -1) { std::this_thread::sleep_for(std::chrono::seconds(2)); continue; }

        uintptr_t base = get_module_base(pid, "libil2cpp.so");
        if (base == 0) { std::this_thread::sleep_for(std::chrono::seconds(1)); continue; }

        // Se os offsets forem 0, manda dados falsos apenas para teste de overlay
        if (OFFSET_PLAYER_MANAGER == 0) {
            std::string dummy = "10.0,5.0,20.0,1,100.0\n";
            write(pipe_fd, dummy.c_str(), dummy.length());
            std::this_thread::sleep_for(std::chrono::milliseconds(16));
            continue;
        }

        uintptr_t player_mgr = 0;
        if (!read_mem(pid, base + OFFSET_PLAYER_MANAGER, &player_mgr, sizeof(player_mgr))) continue;

        uintptr_t entity_list = 0;
        read_mem(pid, player_mgr + OFFSET_ENTITY_LIST, &entity_list, sizeof(entity_list));
        if (!entity_list) continue;

        for (int i = 0; i < 50; i++) {
            uintptr_t entity = 0;
            if (!read_mem(pid, entity_list + (i * 0x8), &entity, sizeof(entity))) continue;
            if (!entity) continue;

            Vec3 pos; int team = 0; float health = 0;
            read_mem(pid, entity + OFFSET_POS, &pos, sizeof(Vec3));
            read_mem(pid, entity + OFFSET_TEAM, &team, sizeof(int));
            read_mem(pid, entity + OFFSET_HEALTH, &health, sizeof(float));

            if (health <= 0 || health > 1000) continue;

            std::string out = std::to_string(pos.x) + "," + std::to_string(pos.y) + "," + 
                              std::to_string(pos.z) + "," + std::to_string(team) + "," + 
                              std::to_string(health) + "\n";
            write(pipe_fd, out.c_str(), out.length());
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(16));
    }
}

__attribute__((constructor)) void init() {
    std::thread(daemon_loop).detach();
}
