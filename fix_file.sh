#!/bin/bash
awk '
/val filteredComments = routineComments.filterKeys { key ->/ {
    if (in_bad_block == 0) {
        # check if this is the first one or second one (we want to keep the third one or maybe delete all and manually insert it)
    }
}
'
