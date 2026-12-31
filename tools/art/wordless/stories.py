"""Twenty stories told without a word, six pictures each. They are our own, set in places a South Asian speaker knows.

What each picture has to show is in the comment beside it: that is what the two people talk about. core/src/texts/sittings.txt has the questions.
"""
from kit import *

A, K = dict(s=1.15), dict(s=.85, big=1.2)
DADA = look(TAN, SILVER, 'cap', top=CREAM, legs=WHITE, over=WHITE, extra='tash', **A)
BABA = look(DEEP, SILVER, 'turban', top=WHITE, legs=CREAM, over=CLAY, extra='beard', **A)
DADI = look(TAN, SILVER, 'bun', 'sari', WHITE, over=MINT, extra='glasses', **A)
NANI = look(BROWN, SILVER, 'veil', 'kameez', MINT, CREAM, over=CREAM, **A)
MAN = look(BROWN, BLACK, 'short', 'shirt', SKY, NAVY, extra='tash', **A)
ABBU = look(TAN, BLACK, 'short', 'kurta', TEAL, CREAM, extra='beard', **A)
YOUTH = look(BROWN, BLACK, 'short', 'shirt', CLAY, NAVY, **A)
WOMAN = look(TAN, BLACK, 'bun', 'sari', CLAY, over=GOLD, extra='bindi', **A)
AMMI = look(BROWN, BLACK, 'veil', 'kameez', PLUM, CREAM, over=ROSE, **A)
DIDI = look(TAN, BLACK, 'braid', 'kameez', TEAL, CREAM, over=GOLD, **A)
POST = look(BROWN, BLACK, 'cap', 'shirt', '#B99A5E', '#B99A5E', over='#8C6F3A', extra='tash', **A)
GIRL = look(BROWN, BLACK, 'plaits', 'frock', TEAL, over=CLAY, **K)
LADKI = look(TAN, BLACK, 'pony', 'frock', ROSE, over=CLAY, **K)
BOY = look(TAN, BLACK, 'short', 'shirt', GOLD, NAVY, extra='shorts', **K)
LARKA = look(BROWN, BLACK, 'short', 'shirt', MINT, DARKWOOD, extra='shorts', **K)
p = person
def lying(k, x, y, mood='sleep', cover=TEAL): return p(k, x, y, turn=-90, mood=mood) + path(f'M{x-170},{y-34}Q{x-80},{y-62} {x+14},{y-34}V{y+12}H{x-170}Z', cover)
STORIES = {}
def story(name, *pictures): assert len(pictures) >= 6, name; STORIES[name] = [''.join(q) if isinstance(q, (list, tuple)) else q for q in pictures]

story('tray',
    # Mother gives the girl a tray with three cups of tea.
    [wall(), window(60, 90), stove(90, 420), kettle(90, 370), p(AMMI, 215, 430, b=(290, 300)), p(GIRL, 370, 430, d=-1, b=(330, 340), a=(312, 340), mood='grin'), tray(308, 336)],
    # Outside, an old man on a bench gets the first cup.
    [sky(), tree(90, 340), bench(40, 430), p(BABA, 120, 430, 'sit', b=(196, 300), mood='grin'), cup(200, 296), p(GIRL, 320, 430, d=-1, a=(262, 340), b=(270, 344)), tray(262, 340, 2)],
    # The postman, hot from cycling, gets the second.
    [sky(), sun(80, 70), hut(390, 330), cycle(120, 430), p(POST, 200, 440, b=(270, 285), mood='grin'), cup(272, 282), p(GIRL, 380, 440, d=-1, a=(326, 350), b=(332, 354)), tray(322, 350, 1)],
    # Grandmother, on her cot, takes the last.
    [wall('#E6C6A8'), window(300, 70), cot(40, 420, 200), p(DADI, 130, 440, 'sit', b=(205, 310), mood='grin'), cup(208, 306), p(GIRL, 340, 440, d=-1, a=(284, 350), b=(290, 354)), tray(280, 350, 0)],
    # Father waits for his tea, and the tray is empty.
    [wall('#D9D5B8'), window(180, 60), table(20, 430, 150, 100), box(50, 298, 60, 20, CLAY), box(56, 280, 50, 18, TEAL), chair(200, 430), p(MAN, 200, 440, 'sit', b=(278, 320), mood='oh'), p(GIRL, 380, 440, d=-1, a=(324, 350), b=(330, 354), mood='worry'), tray(318, 350, 0)],
    # So the two of them make some more, together.
    [wall(), window(60, 90), stove(240, 420), kettle(240, 370), p(MAN, 120, 430, b=(196, 320), mood='grin'), p(GIRL, 370, 430, d=-1, b=(320, 345), mood='grin'), cup(320, 344), cup(196, 318), heart(240, 170, 1.3)])

story('slipper',
    # A man leaves his two slippers at the door and goes in.
    [sky('#E7D7B4', SAND, 400), door(230, 400, 130, 280, open=True, inside='#8A6B50'), p(ABBU, 295, 402, back=True), slipper(150, 445), slipper(90, 450)],
    # A dog takes one away.
    [sky('#E7D7B4', SAND, 400), door(290, 400, 130, 280), dog(130, 440, -1, 1.2, mouth=slipper(82, -56, .9)), slipper(260, 450)],
    # He comes out: only one is there.
    [sky('#E7D7B4', SAND, 400), door(300, 400, 130, 280), p(ABBU, 190, 440, mood='oh', a=(260, 300), b=(130, 300)), slipper(290, 452), spark(290, 445, 46, CLAY)],
    # He looks under the cot.
    [wall(), window(320, 70), cot(210, 400, 230), p(ABBU, 130, 440, 'squat', lean=48, b=(210, 420), a=(190, 370), mood='worry'), slipper(60, 455), pot(330, 400, .9)],
    # Behind the house the dog and her puppies are asleep on it.
    [sky(), hut(110, 330, 1.1), p(ABBU, 110, 450, mood='oh', b=(180, 300)), dog(320, 430, 1, 1.35, pose='sleep'), slipper(402, 448, 1.4), pup(250, 452), pup(330, 462)],
    # He gives them the other one too, and goes home barefoot.
    [sky(), sun(90, 80), p(dict(ABBU, extra='beard bare'), 120, 440, 'walk', d=-1, mood='grin', a=(60, 280)), slipper(270, 452, 1.2), slipper(400, 454, 1.2, -1), dog(340, 440, 1, 1.25, pose='sleep'), pup(270, 440), pup(400, 442, -1), heart(340, 330, 1.2)])

story('mangoes',
    # At the market a boy buys a basket of mangoes. There is a hole in it.
    [sky(), town(), p(WOMAN, 100, 430, b=(170, 270), mood='grin'), box(20, 330, 160, 110, CLAY), ''.join(mango(40 + k * 28, 320 - (k % 2) * 10) for k in range(5)), p(BOY, 340, 440, d=-1, a=(292, 340), b=(300, 345), mood='grin'), basket(268, 350, .95, hole=True)],
    # He walks home with it on his head, and the first one falls.
    [sky(), tree(400, 330), p(BOY, 200, 440, 'walk', a=(232, 245), b=(170, 245)), basket(204, 244, 1, 5, True), mango(140, 330), path('M160,262q-22,20 -20,44', w=2.4), mango(60, 440), mango(110, 446)],
    # A goat comes after him and eats them.
    [sky(), sun(70, 70), p(BOY, 370, 440, 'walk', a=(400, 245), b=(340, 245)), basket(374, 244, 1, 3, True), mango(290, 446), goat(130, 440, 1, 1.15, low=True), mango(232, 448)],
    # More fall, and the goat grows fatter.
    [sky(), hut(420, 330, .8), p(BOY, 390, 440, 'walk', a=(420, 245), b=(360, 245)), basket(394, 244, 1, 1, True), mango(318, 340), goat(150, 440, 1, 1.25, 34, mouth=mango(84, -78, .8))],
    # At home his grandmother looks in: a single mango.
    [wall(), door(300, 370, 120, 270, open=True, inside=SKY), p(DADI, 130, 440, b=(190, 310), mood='oh'), p(BOY, 300, 440, d=-1, a=(250, 340), b=(256, 346), mood='oh'), basket(222, 358, 1, 1, True)],
    # Behind him stands the goat, round as a pot. They laugh.
    [wall(), door(290, 370, 160, 290, open=True, inside=SKY), goat(380, 440, -1, 1.35, 60, mouth=mango(84, -74, .7)), p(DADI, 80, 440, mood='grin', b=(150, 300)), p(BOY, 200, 440, mood='grin', b=(250, 350)), basket(190, 470, .7, 0, True)])

story('kite',
    # A boy and a girl fly a kite.
    [sky(), cloud(90, 90), kite(350, 100, 1.2, 20), line((336, 146), (190, 330), w=2), p(BOY, 150, 440, mood='grin', b=(190, 330), a=(180, 350)), p(LADKI, 280, 440, mood='grin', a=(330, 268))],
    # It gets caught in a tree.
    [sky(), tree(340, 420, 1.45), kite(330, 150, 1.1, 40), p(BOY, 90, 440, mood='oh', a=(140, 290)), p(LADKI, 180, 440, mood='oh', a=(225, 280))],
    # They jump, but can't reach it.
    [sky(), tree(340, 420, 1.45), kite(330, 150, 1.1, 40), p(BOY, 200, 415, 'jump', mood='shout', a=(240, 230), b=(215, 225)), p(LADKI, 90, 440, mood='worry'), path('M176,440h50M184,450h34', w=3)],
    # A monkey up there takes the kite.
    [sky(), tree(300, 440, 1.6), monkey(290, 190, -1, 1.1, a=(44, -50)), kite(236, 140, .9, -20), p(BOY, 70, 450, mood='oh', a=(120, 300)), p(LADKI, 430, 450, d=-1, mood='shout', a=(385, 300))],
    # The girl holds up a banana.
    [sky(), tree(330, 440, 1.6), monkey(310, 200, -1, 1.1, a=(50, -10)), kite(372, 160, .8, 30), p(LADKI, 130, 450, mood='grin', a=(180, 280)), banana(186, 262, 1, 10), p(BOY, 50, 450, mood='worry')],
    # The monkey eats the banana, and the kite flies again.
    [sky(), tree(400, 440, 1.3), monkey(380, 230, -1, 1, a=(36, -60), b=(30, -60)), banana(350, 170, .8), kite(190, 80, 1.1, -10), line((190, 124), (140, 320), w=2), p(BOY, 100, 450, mood='grin', b=(140, 330), a=(140, 322)), p(LADKI, 230, 450, mood='grin', a=(280, 268))])

story('umbrella',
    # A girl walks in the rain under a big umbrella.
    [sky('#B9C7CC', '#93A87A'), cloud(100, 60, 1.2, GREY), cloud(330, 50, 1.4, GREY), rain(1), p(GIRL, 230, 440, 'walk', a=(268, 330), mood='happy'), umbrella(268, 340, 1.25)],
    # An old man stands under a tree, wet through.
    [sky('#B9C7CC', '#93A87A'), rain(2), tree(370, 420, 1.35), p(BABA, 370, 440, d=-1, mood='sad', a=(350, 310), b=(385, 315)), p(GIRL, 120, 440, a=(156, 330), mood='oh'), umbrella(156, 340, 1.1)],
    # She shares it with him.
    [sky('#B9C7CC', '#93A87A'), cloud(90, 40, 1.2, GREY), rain(3), p(BABA, 290, 440, 'walk', a=(240, 280), mood='grin'), umbrella(240, 300, 1.7), p(GIRL, 170, 440, 'walk', mood='grin')],
    # Then come a woman with a goat, and there is little room left.
    [sky('#B9C7CC', '#93A87A'), rain(4), p(AMMI, 360, 440, d=-1, mood='grin'), p(BABA, 260, 440, a=(236, 270), mood='grin'), umbrella(240, 320, 1.7), goat(200, 455, 1, .8), p(GIRL, 90, 440, mood='happy')],
    # They are all dry, and the girl is out in the rain, dancing.
    [sky('#B9C7CC', '#93A87A'), rain(5), p(AMMI, 420, 430, d=-1, mood='grin'), p(BABA, 330, 430, d=-1, a=(300, 270), mood='grin'), goat(280, 445, -1, .75), umbrella(330, 300, 1.75), p(GIRL, 110, 430, 'jump', mood='grin', a=(160, 260), b=(66, 262)), oval(110, 446, 70, 12, WATER)],
    # The sun comes out, and they drink tea at a stall.
    [sky(), sun(80, 70), path('M130,250Q240,60 430,220', w=16, ink=CLAY) + path('M146,256Q244,84 416,232', w=12, ink=GOLD) + path('M158,262Q248,102 402,242', w=12, ink=TEAL), bench(40, 440, 330), p(GIRL, 90, 440, 'sit', seat=70, mood='grin', b=(140, 330)), cup(142, 326), p(BABA, 180, 440, 'sit', mood='grin', b=(246, 310)), cup(248, 306), p(AMMI, 290, 440, 'sit', mood='grin', b=(356, 310)), cup(358, 306), goat(430, 450, -1, .7)])

story('cow',
    # A cow sits down in the middle of the road.
    [flat(0, 0, 480, 480, SKY), town(300), road(300), cow(240, 430, sit=True, s=1.2)],
    # A bus and a car have to stop behind her.
    [flat(0, 0, 480, 480, SKY), town(270), road(270), bus(150, 370, .95), car(410, 360, .8, -1), cow(270, 460, sit=True, s=1.05), rays(300, 280, 16)],
    # The driver shouts and waves his arms. She doesn't mind.
    [flat(0, 0, 480, 480, SKY), road(300), bus(40, 400, 1.1), p(MAN, 190, 440, mood='shout', a=(262, 210), b=(120, 210)), rays(262, 205, 26, 300, 420), cow(370, 450, sit=True, s=.95)],
    # Two men push her.
    [flat(0, 0, 480, 480, SKY), road(300), cow(360, 450, sit=True, s=1.05), p(YOUTH, 70, 440, lean=22, a=(170, 320), b=(165, 330), mood='angry'), p(MAN, 170, 445, lean=26, a=(270, 340), b=(266, 350), mood='shout', feet=((120, 445), (176, 445)))],
    # A little girl comes with green grass.
    [flat(0, 0, 480, 480, SKY), road(300), cow(150, 450, sit=True, s=1), p(GIRL, 380, 440, d=-1, mood='grin', a=(330, 330), b=(336, 334)), tuft(326, 340, 1.2), p(MAN, 450, 430, d=-1, mood='oh')],
    # The cow gets up and follows her, and the road is clear.
    [flat(0, 0, 480, 480, SKY), town(290), road(290), bus(110, 380, .8, faces=4), cow(230, 460, s=1, low=True), p(GIRL, 410, 450, 'walk', mood='grin', b=(368, 350)), tuft(362, 356, 1.1)])

story('bus',
    # A man runs for the bus.
    [flat(0, 0, 480, 480, SKY), road(340), bus(400, 400, 1.05), p(MAN, 140, 440, 'run', mood='shout', a=(214, 240), b=(80, 290)), bag(76, 340, .7)],
    # It goes without him.
    [flat(0, 0, 480, 480, SKY), road(340), bus(440, 380, .7), smoke(310, 370, .6), p(MAN, 150, 440, mood='sad'), bag(90, 446, .9)],
    # He sits on his case by the road. The sun is hot.
    [flat(0, 0, 480, 480, '#F2DFB0'), sun(380, 90, 46), road(340), bag(170, 440, 1.3), p(MAN, 170, 440, 'sit', seat=66, mood='sad', b=(228, 300), a=(222, 304))],
    # An old man on a bicycle stops for him.
    [sky(), road(340), cycle(330, 440, 1.25, -1), p(BABA, 350, 420, 'sit', d=-1, seat=82, mood='grin', a=(284, 300), b=(290, 305), feet=((330, 420), (345, 432))), p(MAN, 110, 440, mood='grin', a=(180, 290)), bag(60, 446, .8)],
    # They ride off, one behind the other.
    [sky(), road(340), cloud(120, 80), cloud(380, 110, .8), p(MAN, 160, 420, 'sit', seat=82, mood='grin', a=(230, 290), b=(120, 300), feet=((190, 420), (204, 426))), bag(112, 350, .6), cycle(240, 440, 1.3), p(BABA, 235, 420, 'sit', seat=88, mood='grin', a=(300, 290), b=(296, 295), feet=((240, 430), (256, 410)))],
    # On the way they pass the bus, which has broken down.
    [flat(0, 0, 480, 480, SKY), road(230), bus(300, 300, .8), smoke(405, 165, .9), p(dict(POST, s=.9), 448, 400, d=-1, mood='sad', a=(400, 260)), at(0, 140, p(MAN, 80, 310, 'sit', seat=82, mood='grin', a=(130, 100), b=(150, 110), feet=((110, 310), (124, 316))), cycle(155, 330, 1.2), p(BABA, 150, 310, 'sit', seat=86, mood='happy', a=(212, 190), b=(208, 195), feet=((156, 320), (170, 300))))])

story('cycle',
    # Grandfather brings a girl a bicycle.
    [sky(), hut(90, 330), cycle(310, 440, 1.05, -1), p(DADA, 400, 440, d=-1, mood='grin', a=(336, 325)), p(LADKI, 130, 440, 'jump', mood='grin', a=(180, 290), b=(90, 290))],
    # He holds it from behind while she rides.
    [sky(), tree(60, 330), cycle(260, 440), p(LADKI, 244, 420, 'sit', seat=100, mood='worry', a=(306, 332), b=(302, 336), feet=((250, 412), (262, 424))), p(DADA, 130, 440, 'walk', lean=14, a=(212, 330), b=(206, 335))],
    # She falls.
    [sky(), cycle(330, 440, 1, 1, turn=-14), p(LADKI, 160, 440, 'floor', mood='cry', b=(120, 420)), spark(210, 420, 34, CLAY), p(DADA, 50, 440, 'run', mood='oh', a=(110, 300))],
    # He puts a bandage on her knee.
    [sky(), tree(400, 340), bench(60, 440, 170), p(LADKI, 150, 440, 'sit', seat=70, mood='sad'), at(196, 374, box(-12, -12, 26, 20, WHITE, 3, line=2.4), line((-5, -2), (7, -2), ink=CLAY, w=3)), p(DADA, 310, 440, 'squat', d=-1, a=(222, 372), b=(230, 378))],
    # She tries again, with him running behind. His hands are off.
    [sky(), sun(410, 70), cycle(320, 440), p(LADKI, 304, 420, 'sit', seat=100, mood='worry', a=(366, 332), b=(362, 336), feet=((310, 412), (322, 424))), p(DADA, 110, 440, 'run', mood='grin', a=(170, 250), b=(70, 250))],
    # Now she takes him for a ride.
    [sky(), cloud(100, 90), cloud(360, 70), p(DADA, 170, 420, 'sit', seat=90, mood='oh', a=(230, 320), b=(120, 250), feet=((200, 424), (212, 420))), cycle(250, 440, 1.2), p(LADKI, 250, 420, 'sit', seat=110, mood='grin', a=(312, 316), b=(306, 320), feet=((256, 412), (268, 424))), rays(80, 380, 20, 150, 210, 3)])

WINDOW = lambda broken: window(300, 80, 130, 110, NAVY if broken else SKY, False) + (path('M340,190L352,150L330,130L366,128L372,96L388,132L418,120L396,152L410,190Z', '#22323F', 2.4) if broken else line((365, 80), (365, 190)))
story('cricket',
    # Children play cricket in the lane.
    [wall('#DDBB90', 330, SAND), WINDOW(False), stumps(110, 430), p(BOY, 150, 440, mood='grin', a=(200, 345), b=(196, 350)), bat(202, 350, -40), p(GIRL, 400, 440, 'run', d=-1, mood='grin', a=(350, 280)), ball(300, 330)],
    # The ball goes through a window.
    [wall('#DDBB90', 330, SAND), WINDOW(True), ball(378, 126, 10), path('M200,330Q260,150 350,130', w=2.6, more='stroke-dasharray="4 12"'), rays(376, 130, 60, 160, 380, 7), stumps(60, 430), p(BOY, 110, 440, mood='oh', a=(160, 340), b=(156, 345)), bat(162, 345, -120), p(GIRL, 260, 440, mood='oh', a=(310, 300))],
    # The others hide. One boy is left standing.
    [wall('#DDBB90', 330, SAND), WINDOW(True), p(GIRL, 60, 440, 'squat', mood='worry'), p(LARKA, 130, 440, 'squat', mood='worry'), box(10, 380, 180, 74, CLAY) + line((10, 404), (190, 404), w=2) + line((10, 430), (190, 430), w=2), p(BOY, 320, 440, d=1, mood='worry', b=(290, 390)), bat(288, 380, 10)],
    # A big man comes out with the ball in his hand.
    [wall('#DDBB90', 330, SAND), door(330, 360, 120, 280, open=True), p(dict(ABBU, s=1.35), 330, 450, d=-1, mood='angry', a=(250, 260), b=(385, 330)), ball(246, 252, 11), p(BOY, 110, 440, mood='worry')],
    # The boy says he is sorry, and holds out his own coins.
    [wall('#DDBB90', 330, SAND), p(BOY, 150, 440, mood='sad', a=(205, 330), b=(200, 336)), ''.join(oval(196 + k * 12, 322 - k % 2 * 6, 7, fill=GOLD, w=2.4) for k in range(3)), p(dict(ABBU, s=1.35), 350, 450, d=-1, mood='oh', a=(300, 340)), ball(296, 336, 11)],
    # And now the man is batting, and everyone plays.
    [wall('#DDBB90', 330, SAND), WINDOW(True), stumps(60, 430), p(dict(ABBU, s=1.3), 120, 445, mood='grin', a=(180, 310), b=(174, 316)), bat(182, 314, -30, 1.1), ball(270, 190), p(BOY, 300, 440, 'jump', d=-1, mood='grin', a=(270, 262), b=(330, 262)), p(GIRL, 375, 440, d=-1, mood='grin', a=(320, 290)), p(LARKA, 435, 440, d=-1, mood='grin')])

story('seed',
    # A girl eats a mango.
    [sky(), hut(380, 330), p(GIRL, 170, 440, 'stand', mood='grin', a=(206, 300), b=(200, 304)), mango(210, 296, 1.3)],
    # She puts the stone in the ground.
    [sky(), hut(380, 330), p(GIRL, 160, 440, 'squat', lean=16, a=(240, 420), b=(234, 424)), path('M210,446Q250,404 296,446Z', DARKWOOD), oval(250, 414, 12, 8, '#E3BE86')],
    # She waters it, and nothing happens.
    [sky(), sun(400, 70), p(GIRL, 130, 440, a=(180, 345), mood='worry'), at(196, 356, bucket(0, 0, .8), turn=60), path('M226,366q16,20 18,60M218,376q14,20 14,50', w=3, ink='#5E94B0'), path('M200,446Q250,412 300,446Z', DARKWOOD)],
    # One day after the rain there is a small green plant.
    [sky('#C6D6D8'), cloud(110, 70, 1, GREY), rain(7, 60, 300), path('M230,446Q280,412 330,446Z', DARKWOOD), path('M280,424V376', w=6, ink='#4F7A3C'), path('M280,392Q250,392 246,366Q276,364 280,392ZM280,378Q310,376 314,350Q284,350 280,378Z', LEAF), p(GIRL, 140, 440, 'jump', mood='grin', a=(190, 280), b=(96, 280))],
    # Years go by: a young tree, and a grown woman beside it.
    [sky(), hut(410, 330, .7), tree(300, 430, .95), p(look(BROWN, BLACK, 'braid', 'kameez', TEAL, CREAM, over=CLAY, **A), 130, 440, a=(190, 300), mood='happy')],
    # She is old now, and her granddaughter eats a mango from the tree.
    [sky(), tree(330, 440, 1.55, fruit=1), bench(40, 440, 150), p(look(BROWN, SILVER, 'bun', 'kameez', TEAL, CREAM, over=CLAY, extra='glasses', **A), 100, 440, 'sit', mood='grin'), p(LADKI, 250, 445, d=-1, mood='grin', a=(214, 302), b=(218, 306)), mango(208, 300, 1.3)])

ROD = lambda x, y, tx, ty, drop: line((x, y), (tx, ty), w=5) + line((tx, ty), (tx, drop), w=1.6)
story('fishing',
    # A man sits by the river, fishing.
    [river(), sun(400, 70), box(-10, 360, 220, 130, '#B99B63'), bucket(60, 360, .9), p(MAN, 140, 372, 'floor', mood='happy', a=(210, 290), b=(200, 300)), ROD(196, 300, 350, 190, 400), oval(350, 402, 5, fill=CLAY)],
    # He pulls out an old shoe.
    [river(), box(-10, 360, 220, 130, '#B99B63'), bucket(50, 360, .9), p(MAN, 140, 440, mood='oh', a=(210, 270), b=(200, 280)), ROD(196, 276, 340, 160, 250), slipper(340, 272, 1.4, turn=70), path('M330,310v14M346,316v14', w=3, ink='#5E94B0')],
    # Then he pulls out a pot.
    [river(), box(-10, 360, 220, 130, '#B99B63'), bucket(50, 360, .9), slipper(90, 372, 1.1), p(MAN, 150, 440, mood='angry', a=(220, 270), b=(210, 280)), ROD(206, 276, 350, 160, 244), pot(350, 296, 1.2), path('M330,310v14M366,316v14', w=3, ink='#5E94B0')],
    # Something big pulls at the line.
    [river(), box(-10, 360, 220, 130, '#B99B63'), pot(40, 366, 1), p(MAN, 150, 440, lean=-24, mood='shout', a=(214, 300), b=(204, 306), feet=((190, 436), (206, 438))), path('M196,310Q300,190 350,330', w=5), line((350, 330), (380, 410), w=1.8), spark(384, 412, 46, WHITE), path('M350,420q30,-30 60,0', w=4, ink=WHITE)],
    # He falls into the water.
    [river(300), path('M240,300l-30,-70M290,300l10,-80M340,300l40,-60', w=6, ink='#5E94B0'), box(-10, 330, 120, 160, '#B99B63'), limb([(262, 420), (250, 340), (222, 290)], NAVY, 18), limb([(292, 420), (296, 336), (326, 288)], NAVY, 18), path('M206,296q-12,-22 6,-24l20,8l-4,14Z', DARKWOOD), path('M314,284l6,-16q22,-4 24,8l-10,16Z', DARKWOOD), flat(110, 366, 380, 130, WATER), path('M190,372q22,-34 45,0t45,0t45,0t45,0', w=5, ink=WHITE), slipper(60, 336), fish(420, 300, 1, -1, 40)],
    # He stands up, wet through, with a fish on his head.
    [river(300), p(MAN, 240, 480, mood='oh', a=(320, 350), b=(160, 350)), fish(240, 206, 1.7, 1, 0), path('M180,300v20M300,290v20M206,380v20M276,390v20', w=4, ink='#5E94B0'), flat(0, 420, 480, 70, WATER), path('M150,424q30,-16 60,0t60,0t60,0', w=4, ink=WHITE), sun(410, 70), rays(240, 200, 60, 200, 340, 5)])

story('roti',
    # A father cooks. His two children are hungry.
    [wall(), window(320, 70), stove(120, 430), pan(120, 376), p(MAN, 220, 440, d=-1, a=(160, 350), b=(166, 356)), p(LADKI, 330, 440, d=-1, mood='sad', b=(318, 370)), p(LARKA, 420, 440, d=-1, mood='sad', b=(408, 370))],
    # His first roti comes out a strange shape.
    [wall(), window(60, 70), p(MAN, 190, 440, mood='worry', a=(260, 260), b=(140, 300)), roti(270, 240, 1.8, odd=True), p(LADKI, 350, 440, d=-1, mood='grin', a=(310, 300)), p(LARKA, 430, 440, d=-1, mood='grin')],
    # The next one burns.
    [wall('#D8C2A2'), stove(130, 430), pan(130, 376, 1, BLACK), smoke(130, 360, 1.3), smoke(200, 250, 1.6), smoke(110, 200, 1.4), p(MAN, 300, 440, d=-1, mood='shout', a=(240, 260), b=(350, 280)), p(LADKI, 420, 440, d=-1, mood='oh', b=(395, 295))],
    # Through the window a crow steals the last good one.
    [wall(), window(220, 70, 170, 130, bars=False), crow(320, 170, 1, 1.4, True, mouth=roti(62, -10, .8)), box(40, 420, 130, 14, WOOD, 3), box(56, 434, 12, 40, WOOD) + box(142, 434, 12, 40, WOOD), oval(104, 414, 44, 8, SILVER), p(MAN, 240, 445, mood='shout', a=(300, 230), b=(180, 250)), p(LARKA, 400, 445, d=-1, mood='oh', a=(370, 290))],
    # The neighbour comes to the door with a full plate.
    [wall(), door(300, 370, 140, 290, open=True, inside=SKY), p(NANI, 350, 440, d=-1, mood='grin', a=(280, 310), b=(286, 316)), oval(272, 312, 46, 8, SILVER), roti(258, 302, .8), roti(272, 294, .8), roti(286, 302, .8), p(MAN, 130, 440, mood='grin', a=(200, 290))],
    # They eat together, and she shows him how it's done.
    [wall(), window(40, 60), mat(90, 410, 300), stove(345, 400), pan(345, 346, .9, SAND), p(LADKI, 60, 440, 'floor', mood='grin', b=(100, 385)), p(LARKA, 150, 450, 'floor', mood='grin', b=(112, 392)), oval(106, 446, 34, 8, SILVER), roti(106, 438, .8), p(MAN, 250, 440, 'floor', mood='grin', a=(312, 320)), roti(314, 306, 1.1), p(NANI, 425, 460, 'floor', d=-1, mood='grin')])

DARK = '#3B4560'
def shadow(d): return at(240, 150, plain(d, '#2A2F44'))
story('lights',
    # A family eats under a bright bulb.
    [wall(), bulb(240), mat(80, 400, 320), p(DADI, 100, 440, 'floor', mood='grin', b=(150, 390)), p(MAN, 210, 420, 'floor', b=(250, 370)), p(GIRL, 320, 440, 'floor', d=-1, mood='grin', b=(280, 390)), p(BOY, 410, 445, 'floor', d=-1, b=(370, 390)), oval(240, 440, 60, 12, SILVER), roti(224, 432, .8), roti(256, 432, .8)],
    # The light goes out.
    [wall(DARK, 360, '#4A4A5C'), bulb(240, False), p(DADI, 100, 440, 'floor', mood='oh', a=(150, 350)), p(MAN, 210, 420, 'floor', mood='oh'), p(GIRL, 320, 440, 'floor', d=-1, mood='cry'), p(BOY, 410, 445, 'floor', d=-1, mood='oh'), flat(0, 0, 480, 480, NIGHT, more='opacity=".62"')],
    # Grandmother lights a lamp.
    [wall('#7A6A5C', 360, '#80705C'), bulb(400, False), dot(230, 330, 170, fill='#FFE9A8" opacity=".35'), p(DADI, 120, 440, mood='grin', a=(195, 330), b=(188, 336)), lamp(206, 326, 1.2), p(GIRL, 330, 440, d=-1, mood='happy'), p(BOY, 420, 440, d=-1, mood='happy')],
    # With her hands she makes a rabbit on the wall.
    [wall('#D9B777', 360, '#80705C'), shadow('M-10,70Q-60,60 -50,10Q-46,-14 -26,-20L-44,-90Q-28,-104 -10,-30L0,-96Q20,-100 14,-20Q46,-10 40,20Q30,40 10,42Q30,60 40,74Z'), lamp(230, 440, 1.2), p(DADI, 90, 450, 'floor', mood='grin', a=(170, 330), b=(166, 336)), p(GIRL, 340, 440, 'floor', d=-1, mood='grin'), p(BOY, 420, 445, 'floor', d=-1, mood='grin')],
    # The children make a bird and a dog.
    [wall('#D9B777', 360, '#80705C'), at(130, 130, plain('M0,20Q-50,-60 -90,-40Q-60,10 -10,40Q0,56 14,40Q60,10 90,-40Q50,-60 0,20Z', '#2A2F44')), at(350, 130, plain('M-60,60V0L-44,-40L-24,-10Q30,-10 66,10L60,24L20,26L58,36L50,48Q10,60 0,60Z', '#2A2F44')), lamp(240, 440, 1.2), p(GIRL, 130, 450, 'floor', mood='grin', a=(180, 350), b=(150, 350)), p(BOY, 350, 450, 'floor', d=-1, mood='grin', a=(300, 350), b=(306, 356)), p(DADI, 430, 440, 'floor', d=-1, mood='grin')],
    # The light comes back, and a small hand switches it off again.
    [wall(), bulb(200), box(376, 170, 40, 54, CREAM, 5), box(388, 182, 16, 28, WHITE, 3), p(BOY, 330, 430, 'jump', mood='grin', a=(384, 240)), p(DADI, 90, 440, 'floor', mood='grin'), p(GIRL, 200, 440, 'floor', mood='grin', a=(250, 340), b=(170, 330)), lamp(140, 460, 1)])

story('letter',
    # The postman brings a woman a letter.
    [sky(), hut(110, 330, 1.2), cycle(400, 430, .9, -1), p(WOMAN, 130, 440, mood='grin', a=(200, 290)), p(POST, 300, 440, d=-1, mood='happy', a=(234, 290)), letter(218, 284)],
    # She puts it on the cot and goes to fetch her glasses.
    [sky('#E7D7B4', SAND, 340), door(330, 380, 120, 280, open=True), cot(40, 430, 210), letter(130, 372, 1.1, 8), p(WOMAN, 330, 440, 'walk', mood='grin')],
    # A goat eats the letter.
    [sky('#E7D7B4', SAND, 340), cot(230, 430, 220), goat(130, 440, 1, 1.35, mouth=letter(84, -72, .8, 12, True)), box(290, 372, 8, 6, WHITE, line=2), box(260, 440, 8, 6, WHITE, line=2)],
    # She comes back with her glasses on. Only a scrap is left.
    [sky('#E7D7B4', SAND, 340), cot(40, 420, 180), goat(110, 455, -1, 1), p(dict(WOMAN, extra='bindi glasses'), 330, 440, d=-1, mood='shout', a=(262, 270), b=(390, 270)), box(240, 446, 16, 12, WHITE, line=2), box(206, 452, 10, 8, WHITE, line=2)],
    # She sits and cries. Someone is coming down the road with a case.
    [sky(), path('M330,330Q300,400 480,480H200Q240,390 316,330Z', SAND), hut(60, 330, .9), bench(50, 440, 140), p(dict(WOMAN, extra='bindi glasses'), 120, 440, 'sit', mood='cry', b=(150, 300)), p(dict(YOUTH, s=.62), 350, 400, 'walk', d=-1, mood='grin', a=(320, 270)), bag(380, 372, .45)],
    # It is her son, who had written that he would come.
    [sky(), sun(410, 70), hut(90, 330, 1.1), p(dict(WOMAN, extra='bindi glasses'), 190, 440, mood='grin', a=(280, 290), b=(270, 310)), p(YOUTH, 285, 440, d=-1, mood='grin', a=(200, 300), b=(210, 280)), bag(380, 446, 1), goat(430, 360, -1, .7), heart(240, 130, 1.4)])

def wheel(x, y, r=110): return path(f'M{x},{y}L{x-60},{y+r+70}M{x},{y}L{x+60},{y+r+70}', w=8, ink=NAVY) + oval(x, y, r, fill='none', w=5) + ''.join(line((x, y), (x + r * math.cos(t), y + r * math.sin(t)), w=3) + path(f'M{n(x+r*math.cos(t)-16)},{n(y+r*math.sin(t)+4)}h32l-6,20h-20Z', c) for t, c in [(k * math.pi / 4, (CLAY, GOLD, TEAL, PLUM)[k % 4]) for k in range(8)])
FLAGS = path('M0,40Q240,90 480,40', w=2.6) + ''.join(poly((x, 42 + 44 * (1 - ((x - 226) / 240) ** 2) * .55), (x + 28, 42 + 44 * (1 - ((x - 212) / 240) ** 2) * .55), (x + 14, 78 + 24 * (1 - ((x - 226) / 240) ** 2)), fill=(CLAY, GOLD, TEAL)[k % 3], w=2.2) for k, x in enumerate(range(16, 460, 44)))
BUNCH = lambda x, y: ''.join(balloon(x + a, y + b, c, (x, y + 130)) for a, b, c in ((-36, 0, CLAY), (0, -30, GOLD), (36, 0, TEAL), (0, 26, PLUM)))
story('fair',
    # A family goes to the fair.
    [sky(), wheel(360, 180), FLAGS, p(MAN, 90, 440, 'walk', mood='grin'), p(GIRL, 185, 445, 'walk', mood='grin', a=(230, 350), b=(140, 350)), p(WOMAN, 285, 440, 'walk', mood='grin', b=(238, 340))],
    # The girl stops to look at the balloons.
    [sky(), FLAGS, p(YOUTH, 340, 440, d=-1, mood='grin', a=(280, 290)), BUNCH(280, 170), p(GIRL, 180, 445, mood='grin', a=(230, 300)), p(MAN, 30, 420, 'walk', d=-1, back=True)],
    # She turns round. Her parents aren't there.
    [sky(), FLAGS, ''.join(p(dict(k, s=.95), x, 400, d=d, back=True) for k, x, d in ((DADA, 60, 1), (AMMI, 150, -1), (POST, 330, 1), (DIDI, 430, -1))), p(GIRL, 240, 455, mood='cry', b=(215, 330))],
    # The balloon man lifts her on to his shoulders.
    [sky(), wheel(60, 200, 90), FLAGS, at(0, 0, p(dict(GIRL, s=.75), 270, 262, 'sit', seat=30, mood='worry', a=(330, 160), feet=((300, 290), (306, 288)))), p(YOUTH, 270, 450, mood='happy', a=(300, 280), b=(190, 330)), BUNCH(190, 190)],
    # From up there she sees them, and they see the balloons.
    [sky(), FLAGS, p(dict(GIRL, s=.75), 150, 262, 'sit', seat=30, mood='grin', a=(220, 150), feet=((180, 290), (186, 288))), p(YOUTH, 150, 450, mood='grin', a=(180, 280), b=(70, 330)), BUNCH(70, 190), p(MAN, 340, 440, d=-1, mood='shout', a=(290, 220)), p(WOMAN, 420, 440, d=-1, mood='shout', a=(370, 230))],
    # She is back in her mother's arms, with a balloon.
    [sky(), wheel(420, 200, 90), FLAGS, p(MAN, 110, 440, mood='grin', a=(180, 300)), p(GIRL, 200, 445, mood='grin', a=(250, 320), b=(170, 270)), balloon(160, 150, CLAY, (170, 270)), p(WOMAN, 290, 440, d=-1, mood='grin', a=(220, 320), b=(240, 340)), p(YOUTH, 400, 440, d=-1, mood='grin', a=(370, 270)), heart(240, 170, 1.2)])

HOUSE = lambda key, **kw: wall('#D9A68B', 390, SAND) + door(290, 390, 130, 290, key=key, **kw)
story('key',
    # A woman comes home with shopping and stops at her door. The key is in the lock.
    [HOUSE(True), p(DIDI, 130, 440, 'walk', mood='happy', b=(100, 340)), sack(96, 402, .9, TEAL)],
    # She looks for the key in her bag.
    [HOUSE(True), window(60, 100, 120, 100), p(DIDI, 170, 440, mood='worry', a=(230, 330), b=(222, 320)), sack(226, 380, 1, TEAL), rays(226, 300, 18)],
    # She tips everything out on the ground.
    [HOUSE(True), p(DIDI, 110, 440, 'squat', lean=14, mood='worry', a=(190, 410), b=(180, 416)), at(240, 420, sack(0, 0, .9, TEAL), turn=96), ''.join(mango(210 + k * 34, 456 - k % 2 * 10, .9) for k in range(4)), oval(180, 452, 12, 12, SILVER), box(356, 436, 34, 20, CLAY, 3)],
    # A neighbour's boy climbs in through the window.
    [wall('#D9A68B', 390, SAND), window(230, 110, 150, 140, '#4B3A30', False), p(BOY, 290, 260, 'run', mood='grin', lean=30, a=(350, 170), b=(340, 200), feet=((230, 300), (270, 262))), box(223, 244, 164, 16, WOOD), p(DIDI, 130, 440, mood='worry', a=(200, 300), b=(190, 310))],
    # He opens the door from inside and points at the lock.
    [wall('#D9A68B', 390, SAND), box(250, 100, 130, 290, '#5B4636'), p(BOY, 320, 420, d=-1, mood='grin', a=(268, 320)), poly((250, 100), (190, 124), (190, 420), (250, 390), fill=TEAL), oval(206, 268, 6, fill=GOLD), keyring(206, 274, 1.3), spark(206, 300, 50), p(DIDI, 90, 440, mood='oh')],
    # It was there all the time. They laugh and eat mangoes.
    [wall('#D9A68B', 390, SAND), door(330, 390, 110, 280), bench(60, 450, 230), p(DIDI, 120, 450, 'sit', mood='grin', a=(185, 300), b=(176, 306)), keyring(188, 300, 1.2), p(BOY, 240, 450, 'sit', seat=66, mood='grin', a=(282, 335), b=(276, 340)), mango(286, 330, 1.2), mango(400, 452), mango(430, 456)])

story('nest',
    # A man goes to work by bicycle. There is a basket on it.
    [sky(), hut(90, 330), cycle(290, 440, 1.1, basket=True), p(MAN, 150, 440, mood='happy', a=(222, 340))],
    # In the morning a bird has made a nest in the basket, with eggs in it.
    [sky(), tree(60, 340), cycle(230, 440, 1.3, basket=True), nest(318, 338, 1, eggs=3), bird(330, 300, -1, 1.2), p(MAN, 90, 440, mood='oh', a=(150, 290))],
    # So he walks, in the hot sun.
    [flat(0, 0, 480, 480, '#F2DFB0'), sun(390, 80, 44), road(340), p(MAN, 200, 440, 'walk', mood='worry', a=(236, 220), b=(150, 320)), bag(146, 366, .6), path('M250,170q8,14 0,18M160,180q-8,14 0,18', w=3, ink='#5E94B0')],
    # He puts an umbrella over the nest in the rain.
    [sky('#B9C7CC', '#93A87A'), rain(9), cycle(250, 440, 1.3, basket=True), nest(338, 338, 1, eggs=1), bird(340, 310, -1, 1.2), p(MAN, 130, 440, mood='happy', a=(204, 290)), at(204, 296, umbrella(0, 0, 1.2, NAVY), turn=38)],
    # The eggs hatch, and the mother feeds her young.
    [sky(), cycle(210, 440, 1.3, basket=True), nest(298, 338, 1.1, chicks=3), bird(370, 280, -1, 1.3, fly=True), p(MAN, 90, 440, mood='grin', a=(150, 280), b=(60, 280))],
    # They fly off, and he rides again.
    [sky(), road(350), cloud(80, 80), *[bird(x, y, 1, .8, GOLD, True) for x, y in ((330, 90), (390, 130), (430, 70))], bird(280, 140, 1, 1.1, fly=True), cycle(220, 440, 1.3, basket=True), p(MAN, 200, 420, 'sit', seat=90, mood='grin', a=(268, 304), b=(150, 230), feet=((212, 428), (228, 410)))])

def shirt(x, y, s=1, c=CLAY, torn=False, stripe=True): return at(x, y, path('M-40,-50L-14,-60Q0,-48 14,-60L40,-50L66,-14L46,-2L36,-18V60H-36V-18L-46,-2L-66,-14Z', c), path('M-36,0H36M-36,20H36M-36,40H36', w=3, ink=GOLD) if stripe else '', path('M10,60L16,24L26,40L30,60Z', SAND, 2.4) if torn else '', s=s)
STRIPE = lambda x, y, w, k=3: ''.join(line((x - w, y + j * 14), (x + w, y + j * 14), ink=GOLD, w=3) for j in range(k))
SEW = lambda x, y: box(x - 60, y - 12, 120, 12, WOOD, 2) + path(f'M{x-40},{y-12}V{y-24}H{x+10}V{y-52}H{x-34}V{y-70}H{x+34}V{y-12}Z', INK) + oval(x + 42, y - 44, 15, fill=GREY) + box(x - 50, y, 8, 80, DARKWOOD) + box(x + 42, y, 8, 80, DARKWOOD)
RED = dict(top=CLAY)
story('shirt',
    # Father has a new striped shirt.
    [wall(), box(300, 110, 120, 230, WOOD, 6), box(312, 122, 96, 206, SKY, 4), p(dict(MAN, **RED), 180, 440, mood='grin', a=(250, 300), b=(130, 310)), STRIPE(180, 280, 23, 4), rays(180, 160, 50, 210, 330, 5)],
    # It catches on a nail and tears.
    [sky('#E7D7B4', SAND, 340), box(330, 100, 40, 300, WOOD), line((330, 300), (306, 300), w=6), p(dict(MAN, **RED), 210, 440, d=-1, mood='shout', a=(140, 250), b=(260, 260)), STRIPE(210, 280, 22, 4), poly((230, 330), (300, 300), (236, 306), fill=CLAY), spark(300, 300, 32, INK)],
    # A tailor makes a small shirt out of it.
    [wall('#CFC6A5'), SEW(140, 360), p(DADA, 290, 440, 'sit', d=-1, seat=62, mood='happy', a=(214, 330), b=(220, 336)), chair(290, 440, 1, -1), shirt(120, 180, .8), shirt(330, 130, .5), path('M190,170H270M258,160l14,10l-14,10', w=4)],
    # It fits the boy, and then he grows out of it.
    [wall(), p(dict(BOY, **RED), 100, 440, mood='grin'), STRIPE(100, 310, 16, 4), path('M170,330H230M218,320l14,10l-14,10', w=4), p(look(TAN, BLACK, 'short', 'shirt', CLAY, NAVY, s=1.12), 340, 440, mood='worry', a=(400, 260), b=(290, 260)), STRIPE(340, 270, 21, 3), flat(319, 322, 43, 15, TAN), line((318, 322), (363, 322))],
    # His mother makes it into a bag.
    [wall('#CFC6A5'), window(320, 70), SEW(340, 370), p(WOMAN, 170, 440, mood='grin', a=(236, 280), b=(228, 290)), at(240, 330, path('M-22,-40q0,-30 22,-30t22,30', w=5), box(-38, -42, 76, 84, CLAY, 5), path('M-38,-20H38M-38,0H38M-38,20H38', w=3, ink=GOLD))],
    # When the bag wears out, there is still enough for a doll.
    [wall(), window(60, 60), mat(120, 410, 260), p(LADKI, 200, 440, 'floor', mood='grin', a=(256, 370), b=(246, 376)), at(262, 360, oval(0, -30, 16, 16, BROWN), dot(-5, -32, 2.4), dot(6, -32, 2.4), path('M-5,-24q5,5 10,0', w=2), path('M-17,-32a17,17 0 0,1 34,0Z', BLACK, 2.4), path('M-10,-14H10L24,30H-24Z', CLAY), path('M-13,0H13M-17,14H17', w=3, ink=GOLD), limb([(-10, -10), (-26, 6)], BROWN, 5), limb([(10, -10), (26, 6)], BROWN, 5)), p(YOUTH, 390, 440, d=-1, mood='grin', a=(330, 300))])

BEDROOM = wall('#5F6B8A', 380, '#6E6A78')
story('drum',
    # Night. A man is asleep.
    [BEDROOM, window(300, 70, 120, 110, NIGHT), at(0, 0, moon(370, 110)), cot(60, 430, 340), lying(MAN, 350, 366)],
    # Music from next door wakes him.
    [BEDROOM, window(300, 70, 120, 110, NIGHT), notes(330, 170, 1, CREAM), notes(380, 140, .8, CREAM), notes(260, 210, .8, CREAM), cot(60, 430, 340), p(MAN, 180, 440, 'sit', mood='angry', a=(212, 246), b=(150, 256))],
    # Angry, he knocks at his neighbour's door.
    [flat(0, 0, 480, 480, NIGHT), moon(70, 80), box(200, 60, 290, 340, '#A9785F'), flat(0, 400, 480, 80, '#5D5A66'), line((0, 400), (480, 400)), door(300, 400, 130, 290, CLAY), p(MAN, 180, 440, mood='angry', a=(262, 260)), rays(290, 250, 18, 130, 230, 3), notes(250, 130, 1, CREAM), notes(150, 110, .8, CREAM)],
    # Inside there is a wedding, and they pull him in.
    [wall('#E8B9A0', 380), FLAGS, p(MAN, 130, 440, mood='oh', a=(200, 310)), p(DIDI, 260, 440, d=-1, mood='grin', a=(196, 306), b=(310, 220)), p(BABA, 390, 440, d=-1, mood='grin', a=(330, 330), b=(420, 330)), drum(380, 350, .9), notes(320, 150)],
    # He dances with everybody.
    [wall('#E8B9A0', 380), FLAGS, p(DIDI, 90, 440, 'jump', mood='grin', a=(150, 210), b=(40, 220)), p(MAN, 240, 440, 'jump', mood='grin', a=(300, 200), b=(180, 200)), p(ABBU, 390, 440, 'jump', d=-1, mood='grin', a=(330, 210), b=(440, 210)), notes(160, 130), notes(320, 140)],
    # Now he is the one with the drum, and another neighbour can't sleep.
    [flat(0, 0, 480, 480, NIGHT), moon(420, 60), box(-10, 90, 260, 400, '#A9785F'), window(60, 140, 130, 120, '#F6DFA0', False), p(dict(DADA, s=.9), 130, 330, mood='angry', a=(180, 190), b=(76, 190)), flat(-8, 263, 256, 230, '#A9785F'), box(53, 256, 144, 14, WOOD), flat(0, 420, 480, 60, '#5D5A66'), line((0, 420), (480, 420)), p(MAN, 360, 455, d=-1, mood='grin', a=(310, 350), b=(410, 350)), drum(360, 365, 1), notes(280, 230, 1, CREAM), notes(290, 320, .8, CREAM)])

COACH = flat(0, 0, 480, 480, '#D7C9A0') + window(60, 60, 140, 110) + window(280, 60, 140, 110) + flat(0, 400, 480, 80, STONE) + line((0, 400), (480, 400))
STATION = flat(0, 0, 480, 480, SKY) + box(-10, 90, 500, 34, CLAY) + box(60, 124, 16, 250, NAVY) + box(400, 124, 16, 250, NAVY) + flat(0, 370, 480, 110, STONE) + line((0, 370), (480, 370))
story('bags',
    # On a train two people each have the same red case.
    [COACH, box(20, 320, 180, 80, TEAL, 8), box(280, 320, 180, 80, TEAL, 8), p(DIDI, 110, 440, 'sit', seat=90, mood='happy'), p(YOUTH, 370, 440, 'sit', d=-1, seat=90, mood='happy'), bag(210, 460, .95), bag(300, 460, .95)],
    # At the station they are in a hurry, and each takes the wrong one.
    [STATION, p(DIDI, 110, 440, 'walk', d=-1, mood='worry', b=(150, 330)), bag(156, 384, .9), p(YOUTH, 360, 440, 'walk', mood='worry', b=(316, 330)), bag(310, 384, .9)],
    # At home she opens it: a drum and toys!
    [wall(), window(320, 70), p(DIDI, 120, 440, mood='oh', a=(190, 260), b=(70, 260)), table(200, 440, 220, 90), box(230, 230, 160, 60, CLAY, 6), box(230, 286, 160, 52, CLAY, 6), drum(280, 276, .7, -14), ball(340, 270, 18, TEAL), kite(372, 250, .6, 20)],
    # And he finds saris in his.
    [wall('#CFC6A5'), window(40, 70), p(YOUTH, 370, 440, d=-1, mood='oh', a=(300, 260), b=(420, 270)), table(70, 440, 220, 90), box(100, 230, 160, 60, CLAY, 6), box(100, 286, 160, 52, CLAY, 6), path('M296,250Q250,240 236,290L250,300Q270,262 300,266Z', GOLD), box(120, 268, 100, 14, PLUM, 4, line=2.4), box(116, 280, 110, 12, TEAL, 4, line=2.4)],
    # Both go back to the station, and see each other.
    [STATION, p(DIDI, 110, 440, 'run', mood='grin', a=(180, 240), b=(70, 330)), bag(66, 386, .85), p(YOUTH, 370, 440, 'run', d=-1, mood='grin', a=(300, 240), b=(410, 330)), bag(414, 386, .85)],
    # They laugh over a cup of tea, the two cases side by side.
    [STATION, bench(70, 440, 320), p(DIDI, 130, 440, 'sit', mood='grin', b=(196, 310)), cup(198, 306), p(YOUTH, 340, 440, 'sit', d=-1, mood='grin', b=(274, 310)), cup(272, 306), bag(200, 474, .8), bag(276, 474, .8), heart(236, 190, 1)])
