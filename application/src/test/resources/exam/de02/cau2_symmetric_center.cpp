/*
 * De 2 - Cau 2 [U - Chuong 1]: Kiem tra mang doi xung quanh trung diem
 * arr[i] == arr[n - 1 - i] voi moi i.
 *
 * Vi du:
 *   {1, 2, 3, 3, 2, 1} -> true
 *   {1, 2, 3, 2}       -> false
 */
#include <iostream>

bool isSymmetricCenter(int arr[], int n) {
    if (arr == nullptr || n < 0) {
        return false;
    }
    int left = 0;
    int right = n - 1;
    while (left < right) {
        if (arr[left] != arr[right]) {
            return false;
        }
        left = left + 1;
        right = right - 1;
    }
    return true;
}

int main() {
    int symmetric[] = {1, 2, 3, 3, 2, 1};
    int notSymmetric[] = {1, 2, 3, 2};

    std::cout << (isSymmetricCenter(symmetric, 6) ? "true" : "false") << std::endl;   // true
    std::cout << (isSymmetricCenter(notSymmetric, 4) ? "true" : "false") << std::endl; // false
    return 0;
}
