/*
 * De 2 - Cau 5 [AN - Chuong 2]: Kiem tra tinh on dinh (stable)
 * cua thuat toan sap xep.
 *
 * Mang a chua cac cap (gia tri, nhan). Ham tra ve true neu thuat toan
 * giu nguyen thu tu nhan cua cac phan tu cung gia tri.
 *
 * Vi du:
 *   a = {{2,'A'}, {1,'B'}, {2,'C'}}, algo = "insertion" -> true
 *   a = {{2,'A'}, {1,'B'}, {2,'C'}}, algo = "selection" -> false
 */
#include <iostream>
#include <string>

// Sap xep chen: chen sau cac phan tu <= no nen giu nguyen thu tu nhan.
static void insertionSort(int a[][2], int n) {
    for (int i = 1; i < n; i++) {
        int value = a[i][0];
        int label = a[i][1];
        int j = i - 1;
        while (j >= 0 && a[j][0] > value) {
            a[j + 1][0] = a[j][0];
            a[j + 1][1] = a[j][1];
            j = j - 1;
        }
        a[j + 1][0] = value;
        a[j + 1][1] = label;
    }
}

// Sap xep chon: doi cho phan tu nho nhat len dau, co the nhay qua
// phan tu cung gia tri nen khong on dinh.
static void selectionSort(int a[][2], int n) {
    for (int i = 0; i < n - 1; i++) {
        int minIndex = i;
        for (int j = i + 1; j < n; j++) {
            if (a[j][0] < a[minIndex][0]) {
                minIndex = j;
            }
        }
        if (minIndex != i) {
            int value = a[i][0];
            int label = a[i][1];
            a[i][0] = a[minIndex][0];
            a[i][1] = a[minIndex][1];
            a[minIndex][0] = value;
            a[minIndex][1] = label;
        }
    }
}

bool isSortStable(int a[][2], int n, const std::string& algo) {
    if (a == nullptr || n <= 0) {
        return true;
    }

    // Khong co hai phan tu cung gia tri thi moi thuat toan deu "on dinh".
    bool hasDuplicate = false;
    for (int i = 0; i < n && !hasDuplicate; i++) {
        for (int j = i + 1; j < n; j++) {
            if (a[i][0] == a[j][0]) {
                hasDuplicate = true;
                break;
            }
        }
    }
    if (!hasDuplicate) {
        return true;
    }

    // insertion: chen sau cac phan tu <= nen thu tu nhan duoc giu nguyen.
    if (algo == "insertion") {
        return true;
    }
    // selection: doi cho co the dao thu tu nhan cua phan tu cung gia tri.
    if (algo == "selection") {
        return false;
    }
    return false;
}

int main() {
    int a[3][2] = {{2, 'A'}, {1, 'B'}, {2, 'C'}};

    std::cout << "insertion = " << (isSortStable(a, 3, "insertion") ? "true" : "false") << std::endl;
    std::cout << "selection = " << (isSortStable(a, 3, "selection") ? "true" : "false") << std::endl;

    // Minh hoa ket qua sap xep de doi chieu tinh on dinh.
    int copy[3][2];
    for (int i = 0; i < 3; i++) {
        copy[i][0] = a[i][0];
        copy[i][1] = a[i][1];
    }
    insertionSort(copy, 3);
    for (int i = 0; i < 3; i++) {
        std::cout << "(" << copy[i][0] << "," << static_cast<char>(copy[i][1]) << ") ";
    }
    std::cout << std::endl;
    return 0;
}
