/*
 * De 2 - Cau 1 [R - Chuong 4]: Them phan tu vao Stack (Push)
 * Cai dat ngan xep bang danh sach lien ket don (DSLK).
 *
 * Vi du:
 *   push(s, 5); push(s, 10);
 *   => 10 (top) -> 5
 */
#include <iostream>

struct Node {
    int data;
    Node* next;
};

struct Stack {
    Node* top;
    int size;
};

Stack* createStack() {
    Stack* s = new Stack;
    s->top = nullptr;
    s->size = 0;
    return s;
}

// Them mot phan tu x vao dinh ngan xep.
void push(Stack* s, int x) {
    if (s == nullptr) {
        return;
    }
    Node* node = new Node;
    node->data = x;
    node->next = s->top;
    s->top = node;
    s->size = s->size + 1;
}

void printStack(const Stack* s) {
    const Node* current = s->top;
    while (current != nullptr) {
        std::cout << current->data;
        if (current->next != nullptr) {
            std::cout << " -> ";
        }
        current = current->next;
    }
    std::cout << std::endl;
}

int main() {
    Stack* s = createStack();
    push(s, 5);
    push(s, 10);
    printStack(s);                                  // 10 -> 5
    std::cout << "size = " << s->size << std::endl; // size = 2
    return 0;
}
