import jpype
import pytest


@pytest.fixture(scope="session", autouse=True)
def shutdown_jvm():
    yield
    if jpype.isJVMStarted():
        jpype.shutdownJVM()
