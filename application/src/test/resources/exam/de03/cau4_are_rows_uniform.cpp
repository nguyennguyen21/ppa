/*
 * De 3 - Cau 4 [AN - Chuong 1]: Kiem tra cac hang ma tran co cung
 * tap gia tri khong (khong quan tam thu tu va tan suat).
 *
 * Vi du:
 *   {{1, 2, 3}, {3, 1, 2}}        -> true
 *   {{1, 2, 3}, {1, 2, 4}}        -> false
 *   {{1, 2, 2}, {2, 1, 1}, {2, 2, 1}} -> true (cung tap {1,2})
 */
#include <iostream>
#include <algorithm>

static int uniqueSorted(const int row[], int n, int out[]) {
    int size = 0;
    for (int i = 0; i < n; i++) {
        bool found = false;
        for (int k = 0; k < size; k++) {
            if (out[k] == row[i]) {
                found = true;
                break;
            }
        }
        if (!found) {
            out[size] = row[i];
            size = size + 1;
        }
    }
    std::sort(out, out + size);
    return size;
}

bool areRowsUniform(int matrix[][50], int m, int n) {
    if (matrix == nullptr || m <= 1) {
        return true;
    }
    int reference[50];
    int referenceSize = uniqueSorted(matrix[0], n, reference);

    for (int i = 1; i < m; i++) {
        int current[50];
        int currentSize = uniqueSorted(matrix[i], n, current);
        if (currentSize != referenceSize) {
            return false;
        }
        for (int k = 0; k < currentSize; k++) {
            if (current[k] != reference[k]) {
                return false;
            }
        }
    }
    return true;
}

int main() {
    int uniform[2][50] = {{1, 2, 3}, {3, 1, 2}};
    int notUniform[2][50] = {{1, 2, 3}, {1, 2, 4}};
    int withDuplicates[3][50] = {{1, 2, 2}, {2, 1, 1}, {2, 2, 1}};

    std::cout << (areRowsUniform(uniform, 2, 3) ? "true" : "false") << std::endl;      // true
    std::cout << (areRowsUniform(notUniform, 2, 3) ? "true" : "false") << std::endl;   // false
    std::cout << (areRowsUniform(withDuplicates, 3, 3) ? "true" : "false") << std::endl; // true
    return 0;
}
