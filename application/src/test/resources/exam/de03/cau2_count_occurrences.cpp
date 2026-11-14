/*
 * De 3 - Cau 2 [U - Chuong 3]: Dem so lan xuat hien cua key trong DSLK.
 *
 * Vi du:
 *   1 -> 2 -> 3 -> 2 -> NULL, key = 2 -> 2
 */
#include <iostream>

struct Node {
    int data;
    Node* next;
};

Node* createNode(int value) {
    Node* node = new Node;
    node->data = value;
    node->next = nullptr;
    return node;
}

int countOccurrences(Node* head, int key) {
    int count = 0;
    Node* current = head;
    while (current != nullptr) {
        if (current->data == key) {
            count = count + 1;
        }
        current = current->next;
    }
    return count;
}

int main() {
    Node* first = createNode(1);
    first->next = createNode(2);
    first->next->next = createNode(3);
    first->next->next->next = createNode(2);

    std::cout << countOccurrences(first, 2) << std::endl; // 2
    std::cout << countOccurrences(first, 7) << std::endl; // 0
    return 0;
}
