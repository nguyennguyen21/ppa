/*
 * De 3 - Cau 3 [AP - Chuong 4]: Chuyen trung to sang hau to
 * (shunting-yard) voi cac toan tu +, -, *, / va dau ngoac.
 *
 * Vi du:
 *   "3+(2*4)" -> "3 2 4*+"
 */
#include <iostream>
#include <string>
#include <cctype>

static int precedence(char op) {
    if (op == '+' || op == '-') {
        return 1;
    }
    if (op == '*' || op == '/') {
        return 2;
    }
    return 0;
}

std::string infixToPostfix(const std::string& infix) {
    std::string output;
    char stack[256];
    int top = -1;

    for (std::size_t i = 0; i < infix.size(); i++) {
        char c = infix[i];
        if (c == ' ') {
            continue;
        }

        if (std::isdigit(static_cast<unsigned char>(c))) {
            std::string number;
            while (i < infix.size() && std::isdigit(static_cast<unsigned char>(infix[i]))) {
                number = number + infix[i];
                i = i + 1;
            }
            i = i - 1;
            if (!output.empty()) {
                output = output + ' ';
            }
            output = output + number;
        } else if (c == '(') {
            stack[++top] = c;
        } else if (c == ')') {
            while (top >= 0 && stack[top] != '(') {
                output = output + stack[top];
                top = top - 1;
            }
            if (top >= 0 && stack[top] == '(') {
                top = top - 1;
            }
        } else {
            while (top >= 0 && stack[top] != '(' &&
                   precedence(stack[top]) >= precedence(c)) {
                output = output + stack[top];
                top = top - 1;
            }
            stack[++top] = c;
        }
    }

    while (top >= 0) {
        if (stack[top] != '(') {
            output = output + stack[top];
        }
        top = top - 1;
    }
    return output;
}

int main() {
    std::cout << infixToPostfix("3+(2*4)") << std::endl;     // 3 2 4*+
    std::cout << infixToPostfix("(1+2)*(3-4)") << std::endl; // 1 2+ 3 4-*
    return 0;
}
