/*
 * De 2 - Cau 4 [AN - Chuong 3]: Kiem tra chu trinh trong DSLK
 * bang thuat toan hai con tro (Floyd's cycle detection).
 *
 * Vi du:
 *   1 -> 2 -> 3 -> 4 -> 2 (quay lai)  -> true
 *   1 -> 2 -> 3 -> 4 -> NULL          -> false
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

bool hasCycle(Node* head) {
    Node* slow = head;
    Node* fast = head;
    while (fast != nullptr && fast->next != nullptr) {
        slow = slow->next;
        fast = fast->next->next;
        if (slow == fast) {
            return true;
        }
    }
    return false;
}

int main() {
    Node* first = createNode(1);
    Node* second = createNode(2);
    Node* third = createNode(3);
    Node* fourth = createNode(4);
    first->next = second;
    second->next = third;
    third->next = fourth;
    fourth->next = second; // tao chu trinh 4 -> 2

    std::cout << (hasCycle(first) ? "true" : "false") << std::endl; // true

    fourth->next = nullptr; // bo chu trinh
    std::cout << (hasCycle(first) ? "true" : "false") << std::endl; // false
    return 0;
}
