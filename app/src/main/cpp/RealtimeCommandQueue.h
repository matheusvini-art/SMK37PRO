#ifndef SMK37_REALTIME_COMMAND_QUEUE_H
#define SMK37_REALTIME_COMMAND_QUEUE_H

#include <array>
#include <atomic>
#include <cstddef>
#include <cstdint>
#include <type_traits>

/**
 * Bounded lock-free MPMC queue based on per-cell sequence numbers.
 *
 * The queue allocates no memory after construction and never blocks. A
 * producer returns false when the queue is full; the audio consumer can
 * therefore drain commands without waiting for a MIDI/UI producer.
 */
template <typename T, std::size_t Capacity>
class RealtimeCommandQueue {
    static_assert(Capacity >= 2, "Queue capacity must be at least two");
    static_assert((Capacity & (Capacity - 1)) == 0, "Queue capacity must be a power of two");
    static_assert(std::is_trivially_copyable<T>::value,
                  "Audio commands must be trivially copyable");

    struct Cell {
        std::atomic<std::size_t> sequence{0};
        T value{};
    };

public:
    RealtimeCommandQueue() noexcept {
        for (std::size_t i = 0; i < Capacity; ++i) {
            cells_[i].sequence.store(i, std::memory_order_relaxed);
        }
    }

    RealtimeCommandQueue(const RealtimeCommandQueue&) = delete;
    RealtimeCommandQueue& operator=(const RealtimeCommandQueue&) = delete;

    bool tryPush(const T& value) noexcept {
        std::size_t position = enqueuePosition_.load(std::memory_order_relaxed);
        for (;;) {
            Cell& cell = cells_[position & (Capacity - 1)];
            const std::size_t sequence = cell.sequence.load(std::memory_order_acquire);
            const std::intptr_t difference =
                static_cast<std::intptr_t>(sequence) - static_cast<std::intptr_t>(position);

            if (difference == 0) {
                if (enqueuePosition_.compare_exchange_weak(
                        position, position + 1, std::memory_order_relaxed)) {
                    cell.value = value;
                    cell.sequence.store(position + 1, std::memory_order_release);
                    return true;
                }
            } else if (difference < 0) {
                return false;
            } else {
                position = enqueuePosition_.load(std::memory_order_relaxed);
            }
        }
    }

    bool tryPop(T& value) noexcept {
        std::size_t position = dequeuePosition_.load(std::memory_order_relaxed);
        for (;;) {
            Cell& cell = cells_[position & (Capacity - 1)];
            const std::size_t sequence = cell.sequence.load(std::memory_order_acquire);
            const std::intptr_t difference =
                static_cast<std::intptr_t>(sequence) - static_cast<std::intptr_t>(position + 1);

            if (difference == 0) {
                if (dequeuePosition_.compare_exchange_weak(
                        position, position + 1, std::memory_order_relaxed)) {
                    value = cell.value;
                    cell.sequence.store(position + Capacity, std::memory_order_release);
                    return true;
                }
            } else if (difference < 0) {
                return false;
            } else {
                position = dequeuePosition_.load(std::memory_order_relaxed);
            }
        }
    }

private:
    alignas(64) std::array<Cell, Capacity> cells_{};
    alignas(64) std::atomic<std::size_t> enqueuePosition_{0};
    alignas(64) std::atomic<std::size_t> dequeuePosition_{0};
};

#endif // SMK37_REALTIME_COMMAND_QUEUE_H
