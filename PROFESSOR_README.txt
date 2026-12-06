Hello!

If you are a student, or want to know how to run this, please go to README.txt.

This Meanimax chess bot AI originally started out as World War Chess. That github repository is here:
https://github.com/Lanse0123/WorldWarChessCode

World War Chess is a large project with multiplayer, steam, bosses, and other logic that expands the scope of
a regular chess board. It had AI, but the AI was incredibly dumb, and ranged from zombies doing random moves,
to vampires that capture highest value piece they can see on their move, and so these did not really count as
intelligent AI models, even though it sometimes felt like they were.

Going from this large scale game down to a single chess board without multiplayer or any other big scope was a huge
change, and the initial commit alone to get rid of most other logic got rid of 20,000 lines of code.

The first few commits made the initial 1v1 version work, and from there, Flame Graph was imported from Bonk Universe.
I used it to continuously optimize the chess bot to the point it is now, and most relevant work has been done and documented
in src/main/jave/lanse/worldwarchess/shared/core/piece, and from there most work was done in NPC, which is the AI you fight,
and the "move" folder, where legal move detection was optimized, and move context was made so I can simulate moves without
actually making them.

There was also some work done in AITrainingManager and BigBrain, but I eventually scrapped those because I forgot how
long it would take to train a chess neural net, and since I already had a hardcoded version, I did not want to train one.
It was also way too inefficient. The code is still there, but commented out, and with the more recent waves of defluffing
the project, the neural net would probably NOT work anymore.

This is not a perfect replica of chess, because "en passant" is broken, and it is technically possible to capture a king
if you manage to promote your pawn, let the enemy move, and then promote to a queen and move it in the same turn, and I
could not figure out how to fix this. That instead uses the World War Chess win screen, and I think that should be fine.

Throughout the rest of the code outside the "ai" and "move" folders, James Felder helped with the World War Chess side,
but did NOT help or participate for this final project, and no outside help was used during the final project creation.

Credits: WWC, Sebastian Lague yt video for giving lots of ideas:
https://www.youtube.com/watch?v=_vqlIPDR2TU

TLDR; main files for final project is NPC, MoveContext, and maybe LegalMoveDetector