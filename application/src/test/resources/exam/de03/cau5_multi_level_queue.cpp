/*
 * De 3 - Cau 5 [AN - Chuong 4]: He thong xu ly tac vu da muc uu tien.
 * 3 muc: 0 = Thap, 1 = Trung binh, 2 = Cao.
 * Uu tien cao hon duoc xu ly truoc; cung muc thi FIFO.
 *
 * Vi du:
 *   addTask("A", 1); addTask("B", 2); addTask("C", 1); addTask("D", 0);
 *   getNextTask() -> "B", "A", "C", "D"
 */
#include <iostream>
#include <string>
#include <queue>

class MultiLevelQueue {
private:
    std::queue<std::string> levels[3];

public:
    void addTask(const std::string& task, int priority) {
        if (priority < 0 || priority > 2) {
            return;
        }
        levels[priority].push(task);
    }

    std::string getNextTask() {
        for (int priority = 2; priority >= 0; priority--) {
            if (!levels[priority].empty()) {
                std::string task = levels[priority].front();
                levels[priority].pop();
                return task;
            }
        }
        return "";
    }

    bool isEmpty() const {
        return levels[0].empty() && levels[1].empty() && levels[2].empty();
    }
};

int main() {
    MultiLevelQueue queue;
    queue.addTask("A", 1);
    queue.addTask("B", 2);
    queue.addTask("C", 1);
    queue.addTask("D", 0);

    std::string order;
    while (!queue.isEmpty()) {
        order = order + queue.getNextTask();
        if (!queue.isEmpty()) {
            order = order + " ";
        }
    }
    std::cout << order << std::endl; // B A C D
    return 0;
}
