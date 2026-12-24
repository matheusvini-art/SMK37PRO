#include "RealtimeCommandQueue.h"

#include <array>
#include <atomic>
#include <cstdint>
#include <iostream>
#include <thread>
#include <vector>

struct TestCommand {
    uint32_t producer = 0;
    uint32_t sequence = 0;
};

int main() {
    {
        RealtimeCommandQueue<TestCommand, 8> queue;
        TestCommand out;
        for (uint32_t i = 0; i < 8; ++i) {
            if (!queue.tryPush(TestCommand{0, i})) return 1;
        }
        if (queue.tryPush(TestCommand{0, 9})) return 2;
        for (uint32_t i = 0; i < 8; ++i) {
            if (!queue.tryPop(out) || out.sequence != i) return 3;
        }
        if (queue.tryPop(out)) return 4;
        if (!queue.tryPush(TestCommand{1, 42})) return 5;
        if (!queue.tryPop(out) || out.producer != 1 || out.sequence != 42) return 6;
    }

    constexpr uint32_t kProducerCount = 4;
    constexpr uint32_t kCommandsPerProducer = 10000;
    constexpr uint32_t kTotal = kProducerCount * kCommandsPerProducer;

    RealtimeCommandQueue<TestCommand, 1024> queue;
    std::array<std::atomic<uint8_t>, kTotal> seen{};
    for (auto& item : seen) item.store(0, std::memory_order_relaxed);

    std::atomic<uint32_t> producersDone{0};
    std::atomic<uint32_t> consumed{0};
    std::atomic<bool> invalidCommand{false};

    std::vector<std::thread> producers;
    std::vector<std::thread> consumers;

    for (uint32_t producer = 0; producer < kProducerCount; ++producer) {
        producers.emplace_back([&, producer] {
            for (uint32_t sequence = 0; sequence < kCommandsPerProducer; ++sequence) {
                const TestCommand command{producer, sequence};
                while (!queue.tryPush(command)) std::this_thread::yield();
            }
            producersDone.fetch_add(1, std::memory_order_release);
        });
    }

    for (uint32_t consumer = 0; consumer < kProducerCount; ++consumer) {
        consumers.emplace_back([&] {
            TestCommand command;
            while (consumed.load(std::memory_order_acquire) < kTotal) {
                if (!queue.tryPop(command)) {
                    // Once all producers have exited, an empty queue is final:
                    // a lost command must fail the final consumed-count assertion.
                    if (producersDone.load(std::memory_order_acquire) == kProducerCount) break;
                    std::this_thread::yield();
                    continue;
                }
                if (command.producer >= kProducerCount ||
                    command.sequence >= kCommandsPerProducer) {
                    invalidCommand.store(true, std::memory_order_release);
                    continue;
                }
                const uint32_t index = command.producer * kCommandsPerProducer + command.sequence;
                if (seen[index].fetch_add(1, std::memory_order_acq_rel) != 0) {
                    invalidCommand.store(true, std::memory_order_release);
                }
                consumed.fetch_add(1, std::memory_order_release);
            }
        });
    }

    for (auto& thread : producers) thread.join();
    for (auto& thread : consumers) thread.join();

    if (invalidCommand.load(std::memory_order_acquire)) return 7;
    if (consumed.load(std::memory_order_acquire) != kTotal) return 8;
    for (const auto& item : seen) {
        if (item.load(std::memory_order_acquire) != 1) return 9;
    }

    std::cout << "RealtimeCommandQueue: sequential and MPMC stress tests passed\n";
    return 0;
}
