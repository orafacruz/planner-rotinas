BEGIN { in_m = 1 }
in_m == 1 {
    if ($0 ~ /STOP/) {
        in_m = 0
        print $0
    }
    next
}
{ print }
