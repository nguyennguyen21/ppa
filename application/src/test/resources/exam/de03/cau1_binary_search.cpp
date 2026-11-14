/*
 * De 3 - Cau 1 [R - Chuong 2]: Tim kiem nhi phan (Binary Search)
 *
 * Vi du:
 *   arr = {1, 2, 4, 6}, l = 0, r = 3, x = 4 -> 2
 *   arr = {1, 2, 4, 6}, l = 0, r = 3, x = 5 -> -1
 */
#include <iostream>

int binarySearch(int arr[], int l, int r, int x) {
    while (l <= r) {
        int mid = l + (r - l) / 2;
        if (arr[mid] == x) {
            return mid;
        }
        if (arr[mid] < x) {
            l = mid + 1;
        } else {
            r = mid - 1;
        }
    }
    return -1;
}

int main() {
    int arr[] = {1, 2, 4, 6};
    std::cout << binarySearch(arr, 0, 3, 4) << std::endl; // 2
    std::cout << binarySearch(arr, 0, 3, 5) << std::endl; // -1
    return 0;
}
