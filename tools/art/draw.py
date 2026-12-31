"""Draws the Library's pictures: python3 tools/art/draw.py writes app/src/main/assets/languages/ur/art.txt, and with a folder also an .svg of each to look at.

Each is 120 by 80. In art.txt "# name | colour" begins one, with what is behind it, and each line after is a colour, a width (0 for a filled shape) and a path.
A mark after a colour, such as CLAY + '*', says that the shape can take another colour. The top of drawings.txt has all the marks, and how to put these drawings together in words.
Drawings and pictures written by hand go in drawings.txt. This program doesn't touch them.
"""
import math, sys
from pathlib import Path
import moves

NAVY, TEAL, GOLD, CLAY, CREAM, ROSE, MINT, SKY, SAND, WHITE, DARK = '1F3A4D', '2F6B5E', 'E9B44C', 'C8553D', 'FBF1DD', 'E3A18F', 'BFD8CF', 'C9DDE6', 'EBD9B4', 'FFFFFF', '14293A'
n = lambda v: f'{v:.1f}'.rstrip('0').rstrip('.')
def circ(x, y, r, ry=None): ry = ry or r; return f'M{n(x-r)},{n(y)}a{n(r)},{n(ry)} 0 1,1 {n(2*r)},0a{n(r)},{n(ry)} 0 1,1 {n(-2*r)},0Z'
def box(x, y, w, h, r=0):
    if not r: return f'M{n(x)},{n(y)}h{n(w)}v{n(h)}h{n(-w)}Z'
    return f'M{n(x+r)},{n(y)}h{n(w-2*r)}a{r},{r} 0 0,1 {r},{r}v{n(h-2*r)}a{r},{r} 0 0,1 {-r},{r}h{n(2*r-w)}a{r},{r} 0 0,1 {-r},{-r}v{n(2*r-h)}a{r},{r} 0 0,1 {r},{-r}Z'
def poly(*p): return 'M' + 'L'.join(f'{n(x)},{n(y)}' for x, y in p) + 'Z'
def arch(x, y, w, h): """A pointed arch standing on y+h."""; return f'M{n(x)},{n(y+h)}V{n(y+h*.45)}Q{n(x)},{n(y+h*.14)} {n(x+w/2)},{n(y)}Q{n(x+w)},{n(y+h*.14)} {n(x+w)},{n(y+h*.45)}V{n(y+h)}Z'
def steam(x, y): return f'M{x},{y}q-4,-4 0,-8t0,-8'
def bubble(x, y, w, h, left=True): return box(x, y, w, h, 7) + (poly((x+8, y+h-2), (x+19, y+h-2), (x+7, y+h+8)) if left else poly((x+w-19, y+h-2), (x+w-8, y+h-2), (x+w-7, y+h+8)))
def star(x, y, r): return 'M' + 'L'.join(f'{n(x+math.sin(k*math.pi/4)*(r if k%2==0 else r*.35))},{n(y-math.cos(k*math.pi/4)*(r if k%2==0 else r*.35))}' for k in range(8)) + 'Z'
P = {}
def pic(name, back, *shapes): P[name] = (back, [(s if len(s) == 3 else (s[0], 0, s[1])) for s in shapes])

def glass(x, y, s=1): return [(WHITE, poly((x, y), (x+20*s, y), (x+16*s, y+27*s), (x+4*s, y+27*s))), (CLAY, poly((x+.9*s, y+6*s), (x+19.1*s, y+6*s), (x+16*s, y+25.5*s), (x+4*s, y+25.5*s))), (GOLD, box(x+.9*s, y+6*s, 18.2*s, 2.4*s))]

pic('welcome', GOLD, (CLAY, box(0, 0, 120, 66)), (SAND, box(0, 66, 120, 14)), (NAVY, arch(36, 4, 48, 62)), (CREAM, arch(42, 11, 36, 55)), (GOLD, circ(60, 30, 5)), (NAVY, 1.2, 'M60,12V25'),
    (GOLD, 2.4, 'M36,22Q48,32 60,20Q72,32 84,22'), (TEAL, circ(48, 27, 2.4)+circ(72, 27, 2.4)), (CREAM, circ(36, 22, 2.6)+circ(60, 20, 2.6)+circ(84, 22, 2.6)),
    (TEAL, 'M44,74q0,-6 5,-6q3,4 9,4q3,0 2,4h-16Z'), (TEAL, 'M64,74q0,-6 5,-6q3,4 9,4q3,0 2,4h-16Z'), (TEAL, box(10, 44, 10, 22, 3)+box(100, 44, 10, 22, 3)), (MINT, circ(15, 38, 9)+circ(105, 38, 9)))
pic('tale', SKY, (GOLD, circ(92, 20, 9)), (MINT, poly((52, 80), (92, 28), (132, 80))), (TEAL, poly((-10, 80), (44, 12), (92, 80))), (WHITE, poly((44, 12), (55.5, 28), (48, 25), (43, 31), (38, 25), (32, 27))),
    (CREAM, 2.4, 'M28,80Q60,70 44,58Q28,50 46,42Q56,36 46,28'), (NAVY, 1.6, 'M44,13V1'), (CLAY, poly((44, 1), (56, 4.5), (44, 8))))
pic('nature', SAND, (GOLD, circ(84, 26, 12)), (WHITE, circ(26, 18, 6)+circ(34, 15, 8)+circ(43, 18, 6)+box(26, 17, 17, 7)), (TEAL, 'M0,46Q18,34 38,44Q62,30 88,42Q104,34 120,44V60H0Z'), (NAVY, box(0, 50, 120, 30)),
    (SKY, 1.8, 'M8,72q5,-4 10,0t10,0M88,64q5,-4 10,0t10,0M78,75q5,-4 10,0t10,0M14,60q4,-3 8,0t8,0'), (CLAY, 'M36,58H86Q80,70 70,70H50Q41,70 36,58Z'), (NAVY, 1.8, 'M61,58V22'), (CREAM, 'M63,24Q82,36 80,54H63Z'), (GOLD, 'M59,30Q46,42 45,54H59Z'))
pic('city', GOLD, (CREAM, circ(60, 78, 62)), (SAND, box(0, 70, 120, 10)), (CLAY, box(10, 34, 14, 36)+box(96, 34, 14, 36)), (NAVY, circ(17, 32, 7)+circ(103, 32, 7)+box(16, 20, 2, 7)+box(102, 20, 2, 7)), (CREAM, arch(13.5, 44, 7, 16)+arch(99.5, 44, 7, 16)),
    (CLAY, 'M28,70V42A32,32 0 0,1 92,42V70Z'), *[(SAND, circ(60+30*math.cos(math.pi*k/10), 42-30*math.sin(math.pi*k/10), 3.6)) for k in range(11)], (CREAM, 'M36,70V44A24,24 0 0,1 84,44V70Z'), (TEAL, 'M42,70V46A18,18 0 0,1 78,46V70Z'), (NAVY, arch(49, 36, 22, 34)), (NAVY, box(59, 1, 2, 9)), (GOLD, circ(60, 3, 2.6)))
pic('food', TEAL, (CREAM, circ(56, 44, 32)), (SAND, circ(56, 44, 26)), (GOLD, 'M36,36a20,16 0 0,1 38,-6L56,50Z'), (CLAY, 1.2, 'M44,31h.1M52,27h.1M60,30h.1M52,37h.1M62,37h.1'), (CLAY, box(40, 48, 26, 7.5, 3)+box(46, 57.5, 26, 7.5, 3)), (NAVY, 1.1, 'M46,49v5.500M53,49v5.500M60,49v5.500M52,58.500v5.500M59,58.500v5.500M66,58.500v5.500'),
    (ROSE, 1.8, circ(72, 45, 5)), (WHITE, 1.4, circ(72, 45, 2.4)), (MINT, circ(98, 24, 11)), (CREAM, circ(98, 24, 8)), (TEAL, circ(95, 23, 1.4)+circ(100, 21, 1.4)+circ(99, 27, 1.4)), (GOLD, 'M94,52l12,20h-24Z'), (CREAM, 1.6, 'M22,16q-3,-3 0,-6M30,13q-3,-3 0,-6'))
pic('bazaar', MINT, (SAND, box(0, 68, 120, 12)), (NAVY, box(18, 26, 3, 44)+box(99, 26, 3, 44)), (CREAM, box(21, 30, 78, 22)), *[(CLAY if k % 2 == 0 else WHITE, f'M{12+k*12},12h12v14a6,6 0 0,1 -12,0Z') for k in range(8)],
    (ROSE, 'M32,34h7l3,4l-3,3v11h-7v-11l-3,-3Z'), (TEAL, 'M54,34h7l3,4l-3,3v11h-7v-11l-3,-3Z'), (GOLD, 'M76,34h7l3,4l-3,3v11h-7v-11l-3,-3Z'), (TEAL, box(14, 52, 92, 18, 2)), (GOLD, circ(28, 50, 5)+circ(37, 50, 5)+circ(32.5, 43.5, 5)), (CLAY, circ(56, 50, 5)+circ(65, 50, 5)+circ(60.5, 43.5, 5)), (ROSE, circ(84, 50, 5)+circ(93, 50, 5)+circ(88.5, 43.5, 5)), (MINT, box(20, 58, 80, 2)))
pic('health', ROSE, (CREAM, circ(60, 40, 33)), (NAVY, 3.4, 'M42,16V30Q42,44 54,44Q66,44 66,30V16M54,44V54Q54,66 67,66Q80,66 80,54V50'), (NAVY, circ(42, 15, 3)+circ(66, 15, 3)), (TEAL, circ(80, 44, 8)), (CREAM, circ(80, 44, 4)), (CLAY, 'M98,24c-3,-6 -11,-3 -9,3q2,5 9,9q7,-4 9,-9c2,-6 -6,-9 -9,-3Z'), (GOLD, box(8, 50, 16, 22, 3)), (NAVY, box(10, 45, 12, 6, 1.5)), (WHITE, box(8, 56, 16, 9)), (CLAY, box(14.7, 57, 2.6, 7)+box(12.5, 59.2, 7, 2.6)))
pic('home', SKY, (GOLD, circ(100, 18, 8)), (MINT, 'M0,62Q30,50 60,60T120,58V80H0Z'), (CREAM, box(32, 34, 56, 38)), (CLAY, poly((24, 36), (60, 10), (96, 36))), (NAVY, box(76, 12, 6, 14)), (TEAL, arch(53, 44, 15, 28)), (GOLD, circ(64, 60, 1.3)), (NAVY, box(37, 44, 11, 11)+box(73, 44, 11, 11)), (GOLD, box(38.5, 45.5, 3.6, 3.6)+box(43, 45.5, 3.6, 3.6)+box(38.5, 50, 3.6, 3.6)+box(43, 50, 3.6, 3.6)+box(74.5, 45.5, 3.6, 3.6)+box(79, 45.5, 3.6, 3.6)+box(74.5, 50, 3.6, 3.6)+box(79, 50, 3.6, 3.6)), (CLAY, box(12, 62, 12, 11, 2)), (TEAL, circ(13, 55, 5)+circ(18, 50, 6)+circ(23, 55, 5)))
def person(x, y, skin, hair, cloth, s=1): return [(cloth, f'M{n(x-19*s)},80V{n(y+30*s)}Q{n(x-19*s)},{n(y+15*s)} {n(x)},{n(y+15*s)}Q{n(x+19*s)},{n(y+15*s)} {n(x+19*s)},{n(y+30*s)}V80Z'), (skin, box(x-4*s, y+7*s, 8*s, 11*s, 3)), (skin, circ(x, y, 10.5*s)), (hair, f'M{n(x-11*s)},{n(y+1*s)}a{n(11*s)},{n(11*s)} 0 0,1 {n(22*s)},0q{n(-6*s)},{n(-1*s)} {n(-9*s)},{n(-6*s)}q{n(-4*s)},{n(5*s)} {n(-13*s)},{n(6*s)}Z')]
BROWN, TAN = '8A5A3C', 'B27B54'
pic('friends', GOLD, (CREAM, circ(60, 44, 40)), (NAVY, circ(78, 40, 13, 16)), *person(42, 36, BROWN, DARK, TEAL, 1.05), *person(78, 38, TAN, NAVY, CLAY, 1.05), (CLAY, 'M60,14c-2.500,-5 -9.500,-2.500 -7.500,2.500q1.800,4 7.500,7.500q5.700,-3.500 7.500,-7.500c2,-5 -5,-7.500 -7.500,-2.500Z'), (GOLD, 1.8, 'M70,56q8,6 16,0'))
pic('opinion', TEAL, (CREAM, bubble(12, 10, 58, 32)), (NAVY, 2.6, 'M22,21H58M22,30H46'), (GOLD, bubble(52, 34, 56, 30, False)), (NAVY, 2.6, 'M62,44H98M62,53H84'))
pic('language', CREAM, (SAND, circ(92, 20, 26)), (NAVY, 6.5, 'M18,36Q18,62 41,62Q64,62 63,34'), (CLAY, poly((41, 28), (47, 34), (41, 40), (35, 34))), (TEAL, poly((74, 60), (76, 50), (104, 10), (111, 15), (83, 55))), (GOLD, poly((100, 15.700), (104, 10), (111, 15), (107, 20.700))), (NAVY, poly((74, 60), (75.200, 54), (79, 56.700))), (NAVY, box(88, 58, 22, 16, 3)+box(93, 53, 12, 6, 1.5)), (GOLD, 1.6, 'M12,73Q36,67 72,73'))
def train(y): return [(CLAY, box(-6, y, 104, 32, 7)), (CREAM, box(-6, y+19, 104, 3.5)), (NAVY, box(4, y+6, 13, 10, 2)+box(23, y+6, 13, 10, 2)+box(42, y+6, 13, 10, 2)+box(61, y+6, 13, 10, 2)), (GOLD, box(80, y+6, 12, 10, 2)), (NAVY, circ(12, y+34, 5)+circ(26, y+34, 5)+circ(68, y+34, 5)+circ(82, y+34, 5)), (SAND, circ(12, y+34, 2)+circ(26, y+34, 2)+circ(68, y+34, 2)+circ(82, y+34, 2))]
pic('farewell', SKY, (ROSE, 'M0,34Q30,20 60,30T120,26V60H0Z'), (GOLD, circ(34, 17, 8)), (SAND, box(0, 70, 120, 10)), (NAVY, box(0, 69, 120, 2)), *train(30), (NAVY, box(106, 14, 2.5, 56)), (TEAL, box(101, 8, 12, 20, 4)), (CLAY, circ(107, 13.5, 3)), (GOLD, circ(107, 22, 3)))
pic('calls', GOLD, (CREAM, circ(60, 40, 34)), (NAVY, box(42, 6, 36, 68, 6)), (SKY, box(45.5, 13, 29, 50, 2)), (CREAM, circ(60, 68.5, 2.2)), (TEAL, circ(60, 38, 12)), (WHITE, 'M54.500,32.500q2,-2.500 3.500,0l1.500,2.500q.5,1.500 -1.200,2.500q1.200,3 4.200,4.200q1,-1.700 2.500,-1.200l2.500,1.500q2.500,1.500 0,3.500q-3,2.500 -8,-2.500t-5,-10.500Z'), (CLAY, 2.6, 'M34,28q-7,12 0,24M26,22q-11,18 0,36M86,28q7,12 0,24M94,22q11,18 0,36'))
def kite(x, y, s, a, b): return [(a, poly((x, y-16*s), (x+14*s, y), (x, y+16*s))), (b, poly((x, y-16*s), (x-14*s, y), (x, y+16*s))), (b, poly((x, y+13*s), (x+5*s, y+22*s), (x, y+20*s))), (a, poly((x, y+13*s), (x-5*s, y+22*s), (x, y+20*s)))]
pic('other', SKY, (WHITE, circ(20, 60, 7)+circ(30, 56, 9)+circ(41, 60, 7)+box(20, 59, 21, 8)), (NAVY, .9, 'M40,48Q52,66 66,82M86,42Q80,64 72,82M66,18Q68,50 69,82'), *kite(40, 28, 1.15, CLAY, GOLD), *kite(88, 26, 1, TEAL, CREAM), *kite(65, 12, .5, GOLD, NAVY), (WHITE, circ(100, 66, 5)+circ(107, 63, 7)+circ(115, 66, 5)+box(100, 65, 15, 6)))
pic('voices', TEAL, (MINT, circ(60, 42, 33)), (NAVY, 5, 'M36,46V42A24,24 0 0,1 84,42V46'), (CLAY, box(29, 42, 13, 23, 5)+box(78, 42, 13, 23, 5)), (NAVY, box(39, 44, 5, 19, 2)+box(76, 44, 5, 19, 2)), (CREAM, 3.4, 'M52,48V56M60,42V62M68,48V56'), (GOLD, 2.6, 'M20,40q-6,12 0,24M100,40q6,12 0,24'))
pic('talks', ROSE, (SAND, box(0, 64, 120, 16)), (CREAM, bubble(16, 6, 40, 20)), (NAVY, circ(28, 16, 2.4)+circ(36, 16, 2.4)+circ(44, 16, 2.4)), (TEAL, bubble(66, 12, 38, 18, False)), (CREAM, 2.2, 'M75,18.500H96M75,24H88'), *glass(28, 42), *glass(72, 42))
pic('speaking', GOLD, (CREAM, circ(60, 40, 33)), (CLAY, box(49, 9, 22, 38, 11)), (CREAM, 1.8, 'M53,20H67M53,27H67M53,34H67'), (NAVY, 3.6, 'M42,34V38A18,18 0 0,0 78,38V34M60,56V68M48,69H72'), (TEAL, 2.8, 'M32,22q-7,12 0,26M88,22q7,12 0,26'))
pic('stories', NAVY, (GOLD, circ(84, 18, 10)), (NAVY, circ(79, 15, 9)), (CREAM, star(28, 16, 5)+star(52, 10, 3.6)+star(106, 34, 4)+star(14, 36, 3)), (CLAY, 'M12,40Q38,30 60,42Q82,30 108,40V74Q82,64 60,76Q38,64 12,74Z'), (CREAM, 'M17,37Q40,28 60,40V71Q40,60 17,68Z'), (WHITE, 'M103,37Q80,28 60,40V71Q80,60 103,68Z'), (TEAL, 1.8, 'M25,42Q40,37 52,43M25,50Q40,45 52,51M25,58Q40,53 52,59M95,42Q80,37 68,43M95,50Q80,45 68,51'), (GOLD, 'M82,48h7v22l-3.500,-3l-3.500,3Z'))
pic('phrases', MINT, (TEAL, box(34, 10, 60, 40, 5)), (GOLD, box(28, 18, 60, 40, 5)), (CREAM, box(22, 26, 64, 42, 5)), (CLAY, 'M31,42q0,-8 8,-9v3q-3.500,1 -3.500,4h3.500v7h-8ZM43,42q0,-8 8,-9v3q-3.500,1 -3.500,4h3.500v7h-8Z'), (NAVY, 2.4, 'M57,38H77M57,45H72M31,56H77'), (CLAY, circ(100, 62, 9)), (WHITE, 2.6, 'M95.500,62l3.300,3.500l6,-7'))
pic('words', CLAY, (CREAM, circ(60, 42, 34)), (NAVY, box(32, 8, 48, 62, 5)), (WHITE, box(39, 12, 37, 54, 2)), (GOLD, box(32, 16, 7, 3)+box(32, 27, 7, 3)+box(32, 38, 7, 3)+box(32, 49, 7, 3)+box(32, 60, 7, 3)), (CLAY, 'M57.500,31c-3,-6 -11,-3 -9,3q2,5 9,9q7,-4 9,-9c2,-6 -6,-9 -9,-3Z'), (NAVY, 2, 'M46,50H70M46,57H62'), (GOLD, poly((72, 66), (74, 57), (96, 30), (102, 35), (80, 62))), (ROSE, poly((92, 35), (96, 30), (102, 35), (98, 40))), (NAVY, poly((72, 66), (73, 61.500), (76, 64))))
pic('world', SAND, (TEAL, 'M0,58Q30,48 60,56T120,54V80H0Z'), (NAVY, 2.4, 'M60,20L44,4M60,20L78,3'), (NAVY, circ(44, 4, 2)+circ(78, 3, 2)), (CLAY, box(24, 18, 72, 50, 7)), (CREAM, box(30, 24, 46, 38, 6)), (TEAL, poly((46, 33), (46, 53), (63, 43))), (GOLD, circ(86, 31, 4)+circ(86, 43, 4)), (CREAM, 1.6, 'M81,53H91M81,57H91'), (NAVY, box(34, 68, 6, 7)+box(80, 68, 6, 7)))
pic('chai', MINT, (SAND, box(0, 62, 120, 18)), (NAVY, 3.4, 'M26,34Q46,2 66,34'), (CLAY, 'M22,36H70Q76,52 68,68H24Q16,52 22,36Z'), (CLAY, 'M68,58Q82,54 84,38L91,40Q90,62 68,66Z'), (NAVY, box(30, 32, 32, 5, 2)+circ(46, 30, 3)), (GOLD, box(20, 48, 52, 3)), *glass(90, 45, 1.05), (WHITE, 2, steam(96, 40)+steam(105, 38)))
pic('letter', SKY, (CLAY, box(22, 14, 76, 52, 4)), (CREAM, box(25, 17, 70, 46, 2)), (SAND, poly((25, 63), (52, 38), (68, 38), (95, 63))), (WHITE, poly((25, 17), (95, 17), (60, 46))), (CLAY, 1.6, 'M25,18L60,46L95,18'), (TEAL, circ(60, 45, 6)), (GOLD, star(60, 45, 4)))
pic('poetry', NAVY, (GOLD, circ(36, 26, 14)), (NAVY, circ(42, 22, 13)), (CREAM, star(60, 14, 4)+star(18, 52, 3)+star(76, 34, 3)+star(104, 12, 4)), (TEAL, 2.6, 'M84,76Q78,58 88,44'), (TEAL, 'M82,62q-14,-2 -15,-11q13,0 15,11ZM82,68q14,0 17,-9q-13,-2 -17,9Z'), (CLAY, circ(90, 36, 11)), (ROSE, 2, 'M90,36m-3,0a3,3 0 1,1 4,3a6,6 0 1,1 4,-8M83,40a8,8 0 0,0 14,2'), (CREAM, 2, 'M14,66H56M14,73H44'))

pic('rain', TEAL, (NAVY, circ(34, 14, 12)+circ(52, 10, 15)+circ(74, 11, 14)+circ(90, 15, 11)+box(34, 12, 56, 14)), (SKY, 2, 'M18,34l-3,9M34,32l-3,9M104,32l-3,9M90,34l-3,8M14,54l-3,9M108,52l-3,9M28,56l-3,9M96,60l-3,9'), (SAND, box(0, 72, 120, 8)), (SKY, 'M30,75q30,-6 60,0q-30,6 -60,0Z'), (CLAY, 'M32,52A28,24 0 0,1 88,52Q83,47 78.7,52Q74,47 69.3,52Q65,47 60,52Q55,47 50.7,52Q46,47 41.3,52Q37,47 32,52Z'), (GOLD, 'M50.7,52Q51,36 60,28Q69,36 69.3,52Q65,47 60,52Q55,47 50.7,52Z'), (CREAM, 2.6, 'M60,28V24M60,52V69q0,5 -4.5,5t-4.5,-5'))
pic('leaving', NAVY, (GOLD, circ(96, 18, 9)), (NAVY, circ(91, 15, 8)), (CREAM, star(18, 16, 4)+star(66, 10, 3)+star(108, 42, 3)), (SAND, box(0, 68, 120, 12)), (CLAY, box(18, 18, 36, 50)), (GOLD, box(22, 22, 28, 46)), (CREAM, poly((22, 22), (38, 27), (38, 74), (22, 68))), (NAVY, circ(34.5, 49, 1.6)), (GOLD, poly((50, 68), (54, 68), (80, 80), (30, 80), (38, 74))), (TEAL, box(72, 42, 32, 28, 4)), (GOLD, box(78, 42, 3.4, 28)+box(94.6, 42, 3.4, 28)), (CREAM, 2.6, 'M82,42V37q0,-2 2,-2h8q2,0 2,2v5'))
pic('taxi', MINT, (SKY, box(8, 14, 16, 44)+box(28, 24, 14, 34)+box(84, 10, 14, 48)+box(102, 22, 14, 36)), (NAVY, box(0, 60, 120, 20)), (GOLD, box(6, 71, 18, 2.4)+box(38, 71, 18, 2.4)+box(70, 71, 18, 2.4)+box(102, 71, 14, 2.4)), (GOLD, 'M38,40L46,22Q47,20 50,20H74Q77,20 79,22L88,40Z'), (NAVY, 'M20,44q0,-5 6,-5H92q10,0 10,8v13H20Z'), (SKY, poly((44, 38), (50, 24), (60, 24), (60, 38))+poly((64, 38), (64, 24), (74, 24), (82, 38))), (CLAY, box(56, 14, 14, 6, 1.5)), (CREAM, circ(98, 48, 3)), (CLAY, box(20, 46, 4, 6)), (DARK, circ(38, 61, 8)+circ(84, 61, 8)), (SAND, circ(38, 61, 3.4)+circ(84, 61, 3.4)))

# ---- Structured input scenes (Phase 1B-2A: pronouns, negation, spatial, weather).
def girl(x, y, skin, hair, cloth, dupatta, s=1):
    return [(cloth, f'M{n(x-18*s)},80V{n(y+29*s)}Q{n(x-18*s)},{n(y+14*s)} {n(x)},{n(y+14*s)}Q{n(x+18*s)},{n(y+14*s)} {n(x+18*s)},{n(y+29*s)}V80Z'),
            (dupatta, f'M{n(x-16*s)},{n(y+18*s)}Q{n(x)},{n(y+26*s)} {n(x+16*s)},{n(y+18*s)}V{n(y+26*s)}Q{n(x)},{n(y+34*s)} {n(x-16*s)},{n(y+26*s)}Z'),
            (hair, circ(x-11*s, y-5*s, 5.5*s)), (skin, box(x-3.5*s, y+7*s, 7*s, 10*s, 2.5)), (skin, circ(x, y, 10*s)),
            (hair, f'M{n(x-10.5*s)},{n(y+1*s)}a{n(10.5*s)},{n(10.5*s)} 0 0,1 {n(21*s)},0q{n(-6*s)},{n(-2*s)} {n(-10*s)},{n(-6*s)}q{n(-4*s)},{n(5*s)} {n(-11*s)},{n(6*s)}Z')]
def bowl(x, y, s=1):
    return [(CREAM, f'M{n(x-13*s)},{n(y)}H{n(x+13*s)}Q{n(x+11*s)},{n(y+12*s)} {n(x)},{n(y+12*s)}Q{n(x-11*s)},{n(y+12*s)} {n(x-13*s)},{n(y)}Z'),
            (GOLD, f'M{n(x-10*s)},{n(y)}Q{n(x)},{n(y-8*s)} {n(x+10*s)},{n(y)}Z'),
            (NAVY, 2, f'M{n(x+6*s)},{n(y-2*s)}L{n(x+17*s)},{n(y-11*s)}')]
def red_x(x, y, r):
    return [(CLAY, 5, f'M{n(x-r)},{n(y-r)}L{n(x+r)},{n(y+r)}M{n(x+r)},{n(y-r)}L{n(x-r)},{n(y+r)}')]
def table(x, y, w):
    return [(BROWN, box(x, y, w, 5, 1.5)), (BROWN, box(x+5, y+5, 5, 25)), (BROWN, box(x+w-10, y+5, 5, 25))]
def mini_house(x, y):
    return [(CREAM, box(x, y, 42, 30)), (CLAY, poly((x-6, y+2), (x+21, y-18), (x+48, y+2))), (TEAL, arch(x+15, y+10, 12, 20)), (GOLD, box(x+5, y+10, 7, 7))]
def walker(x, cloth, skin, hair):
    return [(NAVY, 3.2, f'M{x},{48}L{x-8},72M{x},{48}L{x+8},72'), (cloth, box(x-6, 30, 12, 20, 4)), (skin, circ(x, 22, 6.5)), (hair, f'M{x-6.5},22a6.5,6.5 0 0,1 13,0Z')]

# Pronoun / action scenes (8)
pic('si_boy_eat', SKY, (SAND, box(0, 66, 120, 14)), *person(46, 30, BROWN, DARK, TEAL, 1.05), *bowl(84, 54, 1.2), (CREAM, 1.8, steam(80, 44)+steam(89, 42)))
pic('si_girl_eat', ROSE, (SAND, box(0, 66, 120, 14)), *girl(46, 30, TAN, DARK, CLAY, GOLD, 1.05), *bowl(84, 54, 1.2), (CREAM, 1.8, steam(80, 44)+steam(89, 42)))
pic('si_both_eat', MINT, (SAND, box(0, 66, 120, 14)), *person(32, 32, BROWN, DARK, TEAL, 0.95), *girl(88, 32, TAN, DARK, CLAY, GOLD, 0.95), *bowl(60, 56, 1.15))
pic('si_boy_drink', SKY, (SAND, box(0, 66, 120, 14)), *person(44, 30, BROWN, DARK, NAVY, 1.05), *glass(76, 40, 1.05), (WHITE, 1.8, steam(84, 34)))
pic('si_girl_drink', CREAM, (SAND, box(0, 66, 120, 14)), *girl(44, 30, TAN, DARK, TEAL, GOLD, 1.05), *glass(76, 40, 1.05), (CLAY, 1.8, steam(84, 34)))
pic('si_both_walk', MINT, (GOLD, circ(98, 16, 8)), (SAND, box(0, 64, 120, 16)), *walker(40, TEAL, BROWN, DARK), *walker(76, CLAY, TAN, DARK), (GOLD, 2, 'M16,69H104'))
pic('si_girl_read', SAND, (MINT, box(0, 66, 120, 14)), *girl(46, 29, TAN, DARK, TEAL, ROSE, 1.0), (NAVY, box(66, 44, 34, 24, 3)), (WHITE, box(69, 47, 13, 18, 1)+box(84, 47, 13, 18, 1)), (TEAL, 1.4, 'M72,52H79M72,57H79M87,52H94M87,57H94'))
pic('si_boy_sleep', NAVY, (GOLD, circ(96, 18, 8)), (NAVY, circ(91, 15, 7)), (CREAM, star(24, 16, 4)+star(56, 12, 3)+star(76, 24, 2.5)), (BROWN, box(14, 52, 92, 16, 2)), (BROWN, box(14, 40, 7, 34)+box(99, 48, 7, 26)), (WHITE, box(22, 43, 22, 10, 4)), (TEAL, box(40, 46, 58, 12, 4)), (BROWN, circ(34, 44, 7)))

# Negation scenes (8)
pic('si_door_open', SAND, (NAVY, box(0, 68, 120, 12)), (CLAY, box(32, 12, 56, 56, 2)), (GOLD, box(37, 17, 46, 51)), (WHITE, poly((37, 17), (56, 26), (56, 74), (37, 68))), (NAVY, circ(52, 49, 1.8)))
pic('si_door_closed', SKY, (SAND, box(0, 68, 120, 12)), (CLAY, box(32, 12, 56, 56, 2)), (BROWN, box(37, 17, 46, 51)), (GOLD, circ(75, 44, 3)), (NAVY, box(37, 38, 12, 4, 1)+box(37, 50, 12, 4, 1)))
pic('si_cup_full', MINT, (SAND, box(0, 66, 120, 14)), (WHITE, poly((42, 18), (78, 18), (72, 66), (48, 66))), (TEAL, poly((44, 24), (76, 24), (71, 64), (49, 64))), (GOLD, box(44, 24, 32, 4)), (WHITE, 2, steam(55, 13)+steam(65, 12)))
pic('si_cup_empty', CREAM, (SAND, box(0, 66, 120, 14)), (WHITE, poly((42, 18), (78, 18), (72, 66), (48, 66))), (NAVY, 2.2, poly((42, 18), (78, 18), (72, 66), (48, 66))), (SKY, box(50, 58, 20, 4)))
pic('si_light_on', NAVY, (GOLD, circ(60, 42, 30)), (WHITE, 2.5, 'M60,0V24'), (CREAM, circ(60, 38, 14)), (GOLD, box(53, 21, 14, 7, 2)), (GOLD, 2.8, 'M24,38H34M86,38H96M35,18L42,25M85,18L78,25M35,58L42,51M85,58L78,51'))
pic('si_light_off', DARK, (NAVY, box(0, 0, 120, 80)), (SAND, 2.5, 'M60,0V24'), (NAVY, circ(60, 38, 14)), (SAND, 2, circ(60, 38, 14)), (SAND, box(53, 21, 14, 7, 2)))
pic('si_no_drink', ROSE, (SAND, box(0, 66, 120, 14)), *person(36, 30, BROWN, DARK, NAVY, 0.95), *glass(74, 36, 1.05), *red_x(84, 50, 15))
pic('si_no_eat', CREAM, (SAND, box(0, 66, 120, 14)), *person(36, 30, BROWN, DARK, TEAL, 0.95), *bowl(84, 52, 1.15), *red_x(84, 50, 16))

# Spatial / direction scenes (8)
pic('si_on_table', MINT, (SAND, box(0, 68, 120, 12)), *table(28, 38, 64), (CLAY, box(51, 20, 18, 18, 3)), (WHITE, 1.8, steam(56, 15)+steam(63, 14)))
pic('si_under_table', SKY, (SAND, box(0, 68, 120, 12)), *table(28, 38, 64), (CLAY, box(51, 50, 18, 18, 3)), (GOLD, box(51, 55, 18, 3)))
pic('si_near_table', CREAM, (SAND, box(0, 68, 120, 12)), *table(16, 38, 56), (CLAY, box(86, 50, 18, 18, 3)), (GOLD, box(86, 55, 18, 3)))
pic('si_in_box', SAND, (BROWN, box(32, 34, 56, 38, 3)), (DARK, box(37, 38, 46, 18)), (CLAY, circ(60, 44, 13)), (GOLD, circ(56, 40, 3)), (BROWN, box(32, 48, 56, 24, 2)))
pic('si_out_box', MINT, (SAND, box(0, 68, 120, 12)), (BROWN, box(18, 34, 52, 34, 3)), (DARK, box(23, 38, 42, 10)), (CLAY, circ(92, 55, 13)), (GOLD, circ(88, 51, 3)))
pic('si_to_house', SKY, (MINT, box(0, 66, 120, 14)), *mini_house(66, 36), *walker(20, TEAL, BROWN, DARK), (CLAY, 3.6, 'M32,42H54'), (CLAY, poly((50, 35), (61, 42), (50, 49))))
pic('si_from_house', SAND, (MINT, box(0, 66, 120, 14)), *mini_house(14, 36), *walker(96, CLAY, BROWN, DARK), (NAVY, 3.6, 'M84,42H62'), (NAVY, poly((79, 35), (90, 42), (79, 49))))
pic('si_between_trees', CREAM, (SAND, box(0, 66, 120, 14)), (BROWN, box(16, 42, 8, 24)), (TEAL, circ(20, 34, 15)), (BROWN, box(96, 42, 8, 24)), (TEAL, circ(100, 34, 15)), *mini_house(39, 36))

# Weather contrast (1)
pic('si_sun_bright', SKY, (MINT, box(0, 64, 120, 16)), (GOLD, circ(60, 34, 16)), (GOLD, 3.5, 'M60,8V14M60,54V60M34,34H40M80,34H86M42,16L46,20M78,16L74,20M42,52L46,48M78,52L74,48'), (SAND, box(0, 70, 120, 10)))

moves.add(pic, circ, box, poly)

def svg(name): b, s = P[name]; s = [(c[:6], w, d) for c, w, d in s]; return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 120 80"><rect width="120" height="80" fill="#{b}"/>' + ''.join(f'<path d="{d}" ' + (f'fill="none" stroke="#{c}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round"/>' if w else f'fill="#{c}"/>') for c, w, d in s) + '</svg>'
if __name__ == '__main__':
    top = Path(__file__).resolve().parents[2]
    (top / 'app/src/main/assets/languages/ur/art.txt').write_text(''.join(f'# {k} | {b}\n' + ''.join(f'{c} {n(w)} {d}\n' for c, w, d in s) for k, (b, s) in P.items()))
    for out in sys.argv[1:]:
        Path(out).mkdir(parents=True, exist_ok=True)
        for k in P: (Path(out) / f'{k}.svg').write_text(svg(k))
