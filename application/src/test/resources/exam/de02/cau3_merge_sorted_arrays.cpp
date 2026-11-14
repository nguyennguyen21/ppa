/*
 * De 2 - Cau 3 [AP - Chuong 2]: Tron hai mang da sap xep tang dan.
 *
 * Vi du:
 *   a = {1, 3, 5}, b = {2, 4, 6}
 *   result = {1, 2, 3, 4, 5, 6}
 */
#include <iostream>

void mergeSortedArrays(int a[], int n, int b[], int m, int result[]) {
    int i = 0;
    int j = 0;
    int k = 0;
    while (i < n && j < m) {
        if (a[i] <= b[j]) {
            result[k] = a[i];
            i = i + 1;
        } else {
            result[k] = b[j];
            j = j + 1;
        }
        k = k + 1;
    }
    while (i < n) {
        result[k] = a[i];
        i = i + 1;
        k = k + 1;
    }
    while (j < m) {
        result[k] = b[j];
        j = j + 1;
        k = k + 1;
    }
}

int main() {
    int a[] = {1, 3, 5};
    int b[] = {2, 4, 6};
    int result[6];
    mergeSortedArrays(a, 3, b, 3, result);

    for (int i = 0; i < 6; i++) {
        std::cout << result[i];
        if (i + 1 < 6) {
            std::cout << " ";
        }
    }
    std::cout << std::endl; // 1 2 3 4 5 6
    return 0;
}
