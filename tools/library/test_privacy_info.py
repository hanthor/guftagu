"""The iPhone app's privacy manifest. Apple refuses an app that uses an API on its list without saying why."""
import pathlib, plistlib, re

IOS = pathlib.Path(__file__).resolve().parents[2] / 'iosApp'
PROJECT = (IOS / 'iosApp.xcodeproj/project.pbxproj').read_text()


def test_it_gives_a_reason_for_each_api_the_app_uses():
    info = plistlib.loads((IOS / 'iosApp/PrivacyInfo.xcprivacy').read_bytes())
    # Apple refuses a manifest with keys it doesn't know.
    assert info.keys() == {'NSPrivacyTracking', 'NSPrivacyTrackingDomains', 'NSPrivacyCollectedDataTypes', 'NSPrivacyAccessedAPITypes'}
    assert info['NSPrivacyTracking'] is False
    assert info['NSPrivacyTrackingDomains'] == []
    assert all(a.keys() == {'NSPrivacyAccessedAPIType', 'NSPrivacyAccessedAPITypeReasons'} for a in info['NSPrivacyAccessedAPITypes'])
    assert [(a['NSPrivacyAccessedAPIType'], a['NSPrivacyAccessedAPITypeReasons']) for a in info['NSPrivacyAccessedAPITypes']] == [
        ('NSPrivacyAccessedAPICategoryFileTimestamp', ['C617.1']),
        ('NSPrivacyAccessedAPICategorySystemBootTime', ['35F9.1']),
        ('NSPrivacyAccessedAPICategoryDiskSpace', ['E174.1']),
    ]


def test_it_declares_the_optional_votes_and_what_youtubes_player_collects():
    # Keep these like the suggested answers in store/app-store/README.md.
    info = plistlib.loads((IOS / 'iosApp/PrivacyInfo.xcprivacy').read_bytes())
    assert info['NSPrivacyCollectedDataTypes'] == [{
        'NSPrivacyCollectedDataType': f'NSPrivacyCollectedDataType{kind}',
        'NSPrivacyCollectedDataTypeLinked': True,
        'NSPrivacyCollectedDataTypeTracking': False,
        'NSPrivacyCollectedDataTypePurposes': [f'NSPrivacyCollectedDataTypePurpose{purpose}' for purpose in purposes],
    } for kind, purposes in (
        ('OtherUserContent', ['AppFunctionality', 'Analytics']),
        ('ProductInteraction', ['AppFunctionality', 'Analytics', 'ThirdPartyAdvertising']),
        ('DeviceID', ['AppFunctionality', 'Analytics', 'ThirdPartyAdvertising']),
        ('CoarseLocation', ['AppFunctionality', 'Analytics', 'ThirdPartyAdvertising']),
    )]


def test_xcode_puts_it_in_the_app():
    ref = re.search(r'(\w+) /\* PrivacyInfo\.xcprivacy \*/ = \{isa = PBXFileReference;[^}]* path = PrivacyInfo\.xcprivacy; sourceTree = "<group>";', PROJECT)[1]
    build = re.search(rf'(\w+) /\*[^*]*\*/ = \{{isa = PBXBuildFile; fileRef = {ref} ', PROJECT)[1]
    group = re.search(r'/\* iosApp \*/ = \{\s*isa = PBXGroup;.*?\};', PROJECT, re.S)[0]
    resources = re.search(r'isa = PBXResourcesBuildPhase;.*?\};', PROJECT, re.S)[0]
    assert ref in group and build in resources


def test_no_two_things_in_the_project_share_an_id():
    """Two branches can each take the next free one, and Xcode then drops one of the two."""
    ids = re.findall(r'^\t\t(\w{24})(?: /\*.*?\*/)? = \{', PROJECT, re.M)
    assert ids and len(ids) == len(set(ids))
