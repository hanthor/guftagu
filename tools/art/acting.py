"""Feelings, tastes and small actions: three pointing packs, and the cards of "Act it out" (core/src/texts/acting.txt). draw.py adds them to the others."""
from shapes import *
from packs import body, cloud, leaf
from grammar import boy, girl, man, woman, flower, thought

WATER, RED, PINK = '5FA0B8', 'B23A2E', 'E3A18F'
FLOOR = (SAND, box(0, 68, 120, 12))

# ---- A face, large enough to show what it feels. Its parts are counted from its middle, and it is 21 across before it grows by [s].
OPEN = [(DARK, circ(-4, 0, 1.3)+circ(4, 0, 1.3))]
WIDE = [(WHITE, circ(-4, -.3, 2.7, 3)+circ(4, -.3, 2.7, 3)), (DARK, circ(-4, 0, 1.2)+circ(4, 0, 1.2))]
SHUT = [(DARK, 1.1, 'M-6,0q2,1.6 4,0M2,0q2,1.6 4,0')]
GLAD = [(DARK, 1.1, 'M-6,.6q2,-2.4 4,0M2,.6q2,-2.4 4,0')]
TIGHT = [(DARK, 1.2, 'M-6,-1.6L-2.4,0L-6,1.6M6,-1.6L2.4,0L6,1.6')]
HALF = [(WHITE, circ(-4, 0, 2.3, 2)+circ(4, 0, 2.3, 2)), (DARK, circ(-4, .6, 1.2)+circ(4, .6, 1.2)), (BROWN, box(-6.5, -2.4, 5, 2.3)+box(1.5, -2.4, 5, 2.3))]
DOWN = [(DARK, 1.1, 'M-6,.4h4M2,.4h4'), (DARK, circ(-4, 1.3, .9)+circ(4, 1.3, .9))]
def brows(inner, outer): return [(DARK, 1.2, f'M-6.3,{outer}L-2.2,{inner}M6.3,{outer}L2.2,{inner}')]
SMILE, GRIN = [(DARK, 1.2, 'M-3.6,4.4q3.6,3.6 7.2,0')], [(WHITE, 'M-4.4,3.6H4.4Q3.8,8.4 0,8.4Q-3.800,8.4 -4.4,3.6Z'), (DARK, .7, 'M-4.4,3.6H4.4Q3.8,8.4 0,8.4Q-3.800,8.4 -4.4,3.6Z')]
SAD, FLAT = [(DARK, 1.2, 'M-3.4,6.800q3.4,-3.4 6.800,0')], [(DARK, 1.2, 'M-3,5.6h6')]
CHEEKS = [(PINK, circ(-6.800, 3.6, 2)+circ(6.800, 3.6, 2))]
def round_(r, c=DARK, y=5.6): return [(c, circ(0, y, r, r*1.15))]
TONGUE = [(DARK, 'M-3.6,4H3.6Q3.4,7 0,7Q-3.4,7 -3.6,4Z'), ('D9776A', 'M-2,5.4H2V8.6a2,2 0 0,1 -4,0Z')]

def face(x, y, s, *parts, skin=BROWN, cloth=GOLD, long=False, tilt=0, back=()):
    hair = [(DARK, 'M-12,0Q-13,-13 0,-13Q13,-13 12,0L13.500,17Q0,23 -13.500,17Z')] if long else []
    return move([*back, *hair, (cloth, 'M-20,48V28Q-20,14 0,14Q20,14 20,28V48Z'), (skin, box(-4, 7, 8, 13, 3)), (skin, circ(-10.500, 1, 2, 2.6)+circ(10.500, 1, 2, 2.6)), (skin, circ(0, 0, 10.500)),
                 (DARK, 'M-11,-1Q-11.500,-12.500 0,-12.500Q11.500,-12.500 11,-1Q8,-6.500 1,-7.500Q-5,-7.500 -11,-1Z'), *[q for p in parts for q in p]], x, y, s, tilt)
def child(x, y, *parts, s=1.9, **k): return face(x, y, s, *parts, **k)

def arm(c, skin, *p, w=10, hand=5.6): return [(c, w, 'M'+'L'.join(f'{n(a)},{n(b)}' for a, b in p)), (skin, circ(*p[-1], hand))]
def drop(x, y, s=1): return move([(WATER, 'M0,-5q-5,7 0,9q5,-2 0,-9Z')], x, y, s)
def marks(d, c=CLAY, w=2.4): return [(c, w, d)]
def puff(x, y, s=1, c=WHITE): return move([(c, circ(0, 0, 4)+circ(5, -3, 4.6)+circ(10, 0, 4)+circ(5, 2, 4))], x, y, s)
def note(x, y, c=NAVY): return [(c, 2, f'M{x},{y}v-13l7,-2v12'), (c, circ(x-2.6, y, 3, 2.4)+circ(x+4.4, y-3, 3, 2.4))]
def sun(x, y, r=9): return [(GOLD, circ(x, y, r)), (GOLD, 2.6, ''.join(f'M{n(x+(r+3)*math.cos(k*math.pi/4))},{n(y+(r+3)*math.sin(k*math.pi/4))}L{n(x+(r+8)*math.cos(k*math.pi/4))},{n(y+(r+8)*math.sin(k*math.pi/4))}' for k in range(8)))]
def mug(x, y, c=CLAY): return [(c, f'M{x-9},{y-8}H{x+9}L{x+7},{y+9}H{x-7}Z'), (c, 2.6, f'M{x+9},{y-4}q7,1 5,6t-7,3')]
def glass(x, y, s=1): return move([(WHITE, 'M-8,-13H8L6,13H-6Z'), (WATER, 'M-7.200,-5H7.200L5.600,11.500H-5.600Z')], x, y, s)

def feelings(pic):
    pic('feel_happy', GOLD, *child(60, 32, GLAD, CHEEKS, GRIN, cloth=TEAL), *marks('M24,24L16,18M21,36H11M96,24L104,18M99,36H109', CREAM, 3))
    pic('feel_sad', STEEL, *child(60, 36, OPEN, brows(-5, -3), SAD, cloth=TEAL), *cloud(94, 16, .9, GREY), *marks('M88,24l-2,6M95,25l-2,6M102,24l-2,6', WATER))
    pic('feel_angry', ROSE, *child(60, 34, OPEN, brows(-2.4, -5.4), [(DARK, 1.3, 'M-3.6,7q3.6,-3 7.200,0')], [(RED, circ(-6.800, 3, 2)+circ(6.800, 3, 2))], cloth=TEAL), *puff(18, 22), *puff(91, 22), *marks('M38,28L32,25M82,28L88,25', WHITE))
    pic('feel_scared', NAVY, *child(60, 34, WIDE, brows(-5.6, -4.200), [(DARK, 1.2, 'M-4,6.4q1.300,-2 2.600,0t2.700,0t2.700,0')], cloth=TEAL), *arm(TEAL, BROWN, (30, 82), (26, 62), (37, 46)), *arm(TEAL, BROWN, (90, 82), (94, 62), (83, 46)), *marks('M22,18l-5,5l5,5l-5,5M98,18l5,5l-5,5l5,5', CREAM, 2))
    pic('feel_surprised', SKY, *child(60, 36, WIDE, [(DARK, 1.2, 'M-6.300,-5q2,-2 4.200,0M2.100,-5q2,-2 4.200,0')], round_(2.400), cloth=TEAL), *marks('M60,8V2M36,16L30,9M84,16L90,9M26,34H17M94,34H103', CLAY, 3))
    pic('feel_tired', SAND, (TAN, box(0, 68, 120, 12)), *boy(48, 76, 1.2, hip=(0, -8), legs=(((15, -17), (26, -2)), ((11, -14), (20, -2))), lean=32, arms=(((18, -16), (26, -6)), ((18, -17), (29, -8)))), (CLAY, box(6, 46, 28, 24, 4)), (BROWN, 2.6, 'M13,46q0,-9 7,-9t7,9'), *drop(94, 24), *drop(103, 36, .8), *drop(88, 40, .7))
    pic('feel_worried', MINT, *child(48, 36, OPEN, brows(-5.400, -3.200), [(DARK, 1.2, 'M-3,6.400q2,-2 3.500,-.6t2.500,0')], cloth=TEAL), *arm(TEAL, BROWN, (78, 84), (76, 66), (66, 52)), (WHITE, circ(97, 24, 15)), (NAVY, 2.200, circ(97, 24, 15)+'M97,24V14M97,24L104,29'), *drop(24, 22, .8))
    pic('feel_shy', ROSE, *child(60, 36, DOWN, [(CLAY, circ(-6.400, 3.800, 2.600)+circ(6.400, 3.800, 2.600))], [(DARK, 1.2, 'M-2,5.400q2,1.800 4,0')], cloth=TEAL, tilt=8), *arm(TEAL, BROWN, (26, 84), (34, 70), (50, 56)), *arm(TEAL, BROWN, (92, 84), (84, 70), (62, 57)))
    pic('feel_bored', GREY, (BROWN, box(0, 66, 120, 14)), *child(60, 38, HALF, [(DARK, 1.2, 'M-1,6h5')], cloth=TEAL, tilt=-12), (BROWN, box(0, 68, 120, 12)), *arm(TEAL, BROWN, (20, 70), (38, 68), (42, 52)), *arm(TEAL, BROWN, (104, 70), (80, 68), (66, 69)), *marks('M92,26h3M101,26h3M110,26h3', CREAM, 3.400))
    pic('feel_sleepy', NAVY, (GOLD, circ(102, 16, 8)), (NAVY, circ(97, 13, 7)), (CREAM, star(16, 16, 4)+star(30, 32, 2.600)), *child(56, 38, HALF, [(DARK, 1.2, 'M-2,6h4')], cloth=TEAL, tilt=10), (WHITE, box(66, 46, 40, 24, 9)), *arm(TEAL, BROWN, (84, 84), (100, 76), (86, 64)), *marks('M84,24h7l-7,8h7', CREAM, 2))
    pic('feel_hungry', CREAM, (SAND, box(0, 70, 120, 10)), *boy(34, 76, 1.050, arms=(((-9, -31), (-1, -25)), ((9, -31), (2, -23)))), *thought(84, 28, 60, 44), ('B27B54', circ(84, 32, 17, 6)), (GOLD, circ(81, 28, 10, 5)), (ORANGE, circ(93, 29, 5, 3.600)))
    pic('feel_thirsty', GOLD, (SAND, box(0, 70, 120, 10)), *child(38, 42, HALF, TONGUE, cloth=TEAL, s=1.600), *thought(92, 32, 46, 52), ('5FA0B8', 'M83,19H101L99,45H85Z'), (SKY, 'M83,19H101L100.500,25H83.500Z'), *drop(66, 54, .8))
    pic('feel_cold', SKY, *child(60, 34, OPEN, brows(-4.600, -3.800), [(WHITE, box(-3.600, 4.200, 7.200, 3.200)), (DARK, .7, box(-3.600, 4.200, 7.200, 3.200)+'M-1.800,4.200v3.200M0,4.200v3.200M1.800,4.200v3.200')], cloth=TEAL), (CLAY, box(40, 52, 40, 10, 5)), *arm(TEAL, BROWN, (26, 84), (40, 72), (66, 70)), *arm(TEAL, BROWN, (94, 84), (80, 76), (54, 78)), *marks('M24,30q-5,4 0,8t0,8M96,30q5,4 0,8t0,8', NAVY, 2), *marks('M16,8v10M11,10.500l10,5M21,10.500l-10,5M104,8v10M99,10.500l10,5M109,10.500l-10,5', WHITE, 2))
    pic('feel_hot', ORANGE, *sun(102, 16), *child(50, 38, HALF, round_(2), CHEEKS, cloth=TEAL), *drop(30, 22), *drop(66, 16, .8), *drop(75, 40, .9), *arm(TEAL, BROWN, (80, 84), (90, 70), (88, 58)), *move([(CREAM, 'M0,0L-13,-22Q0,-30 13,-22Z'), (CLAY, 1.400, 'M0,0L-6,-24M0,0V-26M0,0L6,-24')], 88, 56, .9, -14))

def tastes(pic):
    at = lambda *p, **k: child(40, 36, *p, cloth=TEAL, s=1.800, **k)
    pic('taste_sweet', ROSE, *at(GLAD, CHEEKS, SMILE, [('D9776A', circ(3.200, 6.600, 1.600))]), *[q for x, y in ((82, 50), (100, 50), (91, 37)) for q in ((ORANGE, circ(x, y, 9)), (GOLD, circ(x-3, y-3, 1.600)+circ(x+3, y-1, 1.400)+circ(x-1, y+3, 1.400)))], (WHITE, 'M66,58H116L108,67H74Z'))
    pic('taste_sour', LEAF, *at(TIGHT, brows(-3.400, -5), round_(1.500), [(DARK, .8, 'M-3.600,3.600l1.600,1M3.600,3.600l-1.600,1M-3.600,8l1.600,-1M3.600,8l-1.600,-1')]), ('F7D63E', circ(94, 44, 19)), (CREAM, circ(94, 44, 16)), ('F7D63E', ''.join(f'M94,44L{n(94+14*math.cos(a-.3))},{n(44+14*math.sin(a-.3))}Q{n(94+15.500*math.cos(a))},{n(44+15.500*math.sin(a))} {n(94+14*math.cos(a+.3))},{n(44+14*math.sin(a+.3))}Z' for a in (k*math.pi/4 for k in range(8)))))
    pic('taste_salty', SKY, *at(OPEN, brows(-4.600, -4.600), [(DARK, 1.2, 'M-4,6q2,-1.600 4,0t4,0')]), *move([(WHITE, 'M-9,-12H9L11,14H-11Z'), (GREY, 'M-9,-12Q-9,-21 0,-21Q9,-21 9,-12Z'), (DARK, circ(-4, -16, 1)+circ(0, -18, 1)+circ(4, -16, 1)), (STEEL, 'M-10,2H10L11,14H-11Z')], 98, 28, 1, -130), (WHITE, circ(80, 48, 1.800)+circ(86, 54, 1.800)+circ(77, 57, 1.800)+circ(83, 63, 1.800)+circ(74, 65, 1.800)+circ(90, 62, 1.800)), (WHITE, 'M66,74Q80,60 98,74Z'))
    pic('taste_bitter', SAND, *at(TIGHT, brows(-2.600, -5), TONGUE), *move([(LEAF, 'M-24,2Q-20,-10 0,-10Q20,-10 26,-2Q20,10 0,10Q-18,10 -24,2Z'), (TEAL, ''.join(circ(a, b, 1.900) for a, b in ((-15, -2), (-8, -5), (-8, 3), (0, -1), (0, 6), (0, -7), (8, -5), (8, 3), (16, -1)))), (TEAL, 3, 'M26,-2q6,-1 7,-6')], 88, 50, .95, -24))
    pic('taste_spicy', CREAM, *child(40, 36, WIDE, brows(-5.600, -4.400), TONGUE, [(CLAY, circ(-6.800, 3.400, 2.200)+circ(6.800, 3.400, 2.200))], cloth=TEAL, s=1.800, skin='B5593C'), *drop(20, 18, .9), *drop(62, 16, .9), (RED, 'M78,24Q84,18 92,24Q98,46 112,62Q86,58 78,24Z'), (TEAL, 'M76,26Q84,14 94,24Q86,26 76,26Z'), (TEAL, 3, 'M84,19q0,-7 6,-9'), *move([(ORANGE, 'M0,0Q-8,-6 -2,-16Q0,-10 4,-12Q9,-5 0,0Z')], 72, 66, 1.100))
    pic('taste_hot', NAVY, *child(40, 36, SHUT, round_(1.600), cloth=TEAL, s=1.800), *marks('M64,46h8M63,52l7,2', WHITE, 2), *mug(92, 56), (CREAM, 2.600, steam(86, 42)+steam(93, 40)+steam(100, 42)))
    pic('taste_cold', MINT, *child(40, 36, GLAD, round_(1.300), cloth=TEAL, s=1.800), *move([(WHITE, 'M-13,-20H13L10,22H-10Z'), (ORANGE, 'M-12,-11H12L9.500,20H-9.500Z'), (SKY, box(-9, -9, 9, 9, 1.500)+box(1, -4, 9, 9, 1.500)+box(-6, 3, 9, 9, 1.500))], 90, 50), (CLAY, 2.800, 'M58,48L78,30L90,52'))

def small(pic):
    def adult(x, y, *p, skin=BROWN, cloth=NAVY, s=1.800, **k): return face(x, y, s, *p, skin=skin, cloth=cloth, **k)
    stache = [(DARK, 1.700, 'M-3.400,3.200q3.400,-2 6.800,0')]
    pic('cough', MINT, *adult(50, 36, TIGHT, brows(-3.400, -4.800), round_(2), cloth=CLAY), *arm(CLAY, BROWN, (82, 84), (84, 68), (64, 54), hand=7), *puff(80, 42), *puff(96, 34, .8), *marks('M78,28l6,-5M84,56h8', NAVY))
    pic('sneeze', SKY, *child(44, 36, SHUT, brows(-4.600, -4), round_(2.300, y=6), [(CLAY, circ(0, 2.400, 1.500))], skin=TAN, cloth=CLAY, long=True, tilt=12), (WATER, circ(74, 46, 2.400)+circ(83, 40, 2)+circ(84, 51, 2.600)+circ(94, 46, 2)+circ(95, 57, 2.400)+circ(104, 39, 1.800)+circ(106, 51, 2)), *marks('M68,40L80,30M71,54L84,64', WHITE, 2.600))
    pic('yawn', NAVY, (GOLD, circ(22, 16, 8)), (NAVY, circ(17, 13, 7)), *child(60, 36, SHUT, [(DARK, circ(0, 5.400, 3.400, 4)), ('D9776A', circ(0, 7.600, 2, 1.500))], cloth=CLAY), *arm(CLAY, BROWN, (92, 84), (96, 68), (80, 52), hand=6.500), (CREAM, star(98, 18, 3.600)+star(108, 34, 2.600)))
    pic('hug', ROSE, (CREAM, box(0, 68, 120, 12)), *girl(69, 74, 1.050, flip=True, arms=(((9, -33), (19, -38)), ((9, -36), (20, -34)))), *woman(50, 74, 1.180, lean=10, arms=(((12, -31), (22, -28)), ((13, -34), (24, -34)))), *move([(CLAY, 'M0,-4C-3,-10 -11,-7 -9,-1Q-7,4 0,8Q7,4 9,-1C11,-7 3,-10 0,-4Z')], 94, 16, .9), *move([(CLAY, 'M0,-4C-3,-10 -11,-7 -9,-1Q-7,4 0,8Q7,4 9,-1C11,-7 3,-10 0,-4Z')], 26, 20, .6))
    pic('whistle', GOLD, *child(46, 38, OPEN, [(DARK, circ(0, 5.400, 1.300)), (DARK, .8, 'M-3,4l1.200,.8M3,4l-1.200,.8')], cloth=CLAY), *marks('M66,46l8,-3M67,50h8', WHITE), *note(86, 42), *note(102, 26), *note(99, 56))
    pic('think', CREAM, *adult(38, 40, [(WHITE, circ(-4, -.3, 2.400, 2.200)+circ(4, -.3, 2.400, 2.200)), (DARK, circ(-3.200, -1, 1.200)+circ(4.800, -1, 1.200))], stache, [(DARK, 1.100, 'M-1.500,6.400h4')], s=1.700), *arm(NAVY, BROWN, (68, 84), (64, 68), (48, 58), hand=5), *thought(90, 24, 46, 40), (NAVY, 3.400, 'M84,18q0,-6 6,-6q6,0 6,5q0,4 -6,6v3'), (NAVY, circ(90, 33, 2)))
    pic('scratch', SAND, *child(54, 40, OPEN, brows(-5, -4.200), [(DARK, 1.2, 'M-2.400,6l5,-.8')], cloth=CLAY), *arm(CLAY, BROWN, (86, 84), (98, 52), (76, 24)), (BROWN, 3, 'M76,24L68,20M76,24L68,25M77,22L71,15'), *marks('M60,10l-4,-6M70,8l1,-6M82,11l5,-5', CLAY))
    pic('smell', MINT, *child(44, 36, SHUT, CHEEKS, SMILE, skin=TAN, cloth=CLAY, long=True), *move(flower(0, 0), 78, 54, 1.700), *arm(CLAY, TAN, (62, 84), (78, 80), (78, 66), w=9, hand=5), *marks('M62,42q5,-4 9,-2M60,48q5,0 8,2', WHITE, 2))
    pic('stretch', SKY, FLOOR, *sun(100, 18, 8), *woman(54, 75, 1.120, lean=-8, arms=(((-13, -44), (-17, -58)), ((9, -46), (11, -61)))), *marks('M26,24l-6,-3M24,34h-7M80,26l6,-3M82,36h7', WHITE))
    pic('whisper', PLUM, *face(84, 38, 1.650, WIDE, round_(1.300), skin=TAN, cloth=CLAY, long=True), *face(36, 38, 1.650, SHUT, [(DARK, circ(3, 5.400, 1.800))], cloth=GOLD), *arm(GOLD, BROWN, (34, 84), (52, 72), (56, 56), hand=0), *move([(BROWN, box(-3, -12, 6, 22, 3))], 57, 46, 1, 12), *marks('M62,38h3M62,44h3M62,50h3', CREAM, 2))
    pic('shake', CREAM, FLOOR, *man(30, 75, 1.120, arms=(((-9, -34), (-9, -25)), ((11, -33), (25, -31)))), *body(88, 75, 1.120, CLAY, NAVY, TAN, flip=True, arms=(((-9, -34), (-9, -25)), ((11, -33), (25, -31)))), (BROWN, circ(59, 40, 4)), *marks('M59,30v-7M50,31l-5,-5M68,31l5,-5', GOLD, 2.600))
    pic('brush', SKY, *child(48, 36, OPEN, [(WHITE, box(-4.500, 3.600, 9, 4.200, 1)), (DARK, .7, box(-4.500, 3.600, 9, 4.200, 1)+'M-4.500,5.700h9M-1.500,3.600v4.200M1.500,3.600v4.200')], cloth=CLAY), (TEAL, 4, 'M52,47H86'), (WHITE, box(46, 41, 12, 5, 1)), *arm(CLAY, BROWN, (78, 84), (98, 70), (86, 49)), (WHITE, circ(40, 54, 3)+circ(46, 57, 2.400)+circ(36, 60, 1.800)))
    pic('comb_hair', GOLD, *adult(52, 38, OPEN, SMILE, skin=TAN, cloth=PLUM, long=True), *arm(PLUM, TAN, (86, 84), (104, 58), (86, 38)), *move([(CLAY, box(-15, -4, 30, 4, 1)), (CLAY, 1.600, ''.join(f'M{k},0v6' for k in range(-13, 15, 4)))], 80, 32, 1, 76))
    pic('balloon_blow', LEAF, *child(36, 40, OPEN, CHEEKS, round_(1.400), cloth=CLAY, s=1.700), (CLAY, circ(86, 34, 23, 20)), (CLAY, poly((64, 42), (54, 50), (66, 50))), (ROSE, circ(94, 26, 5, 4)), *arm(CLAY, BROWN, (56, 84), (64, 68), (58, 54), w=9, hand=5))
    pic('knock', SAND, (TAN, box(0, 70, 120, 10)), (BROWN, box(70, 4, 42, 66, 1)), (TAN, box(76, 10, 30, 24, 1)+box(76, 40, 30, 24, 1)), (GOLD, circ(104, 37, 2.400)), *man(42, 76, 1.180, arms=(((-9, -34), (-9, -25)), ((13, -35), (23, -45)))), *marks('M62,14l-5,-5M70,8V2M58,24h-7', CLAY))

def add(pic): feelings(pic); tastes(pic); small(pic)
